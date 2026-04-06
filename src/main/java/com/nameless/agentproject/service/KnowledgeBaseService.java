package com.nameless.agentproject.service;

import com.nameless.agentproject.config.AgentProperties;
import com.nameless.agentproject.model.KnowledgeChunk;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class KnowledgeBaseService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseService.class);

    private final AgentProperties properties;
    private final OpenAiCompatibleEmbeddingClient embeddingClient;
    private final List<KnowledgeChunk> chunks = new ArrayList<>();
    private final AtomicBoolean embeddingsReady = new AtomicBoolean(false);

    public KnowledgeBaseService(AgentProperties properties, OpenAiCompatibleEmbeddingClient embeddingClient) {
        this.properties = properties;
        this.embeddingClient = embeddingClient;
    }

    @PostConstruct
    public void loadKnowledgeBase() {
        Path knowledgeRoot = Paths.get(properties.getRag().getKnowledgePath());
        if (!knowledgeRoot.isAbsolute()) {
            knowledgeRoot = Paths.get("").toAbsolutePath().resolve(knowledgeRoot);
        }

        if (!Files.exists(knowledgeRoot)) {
            log.warn("知识库目录不存在: {}", knowledgeRoot);
            return;
        }

        try (Stream<Path> stream = Files.walk(knowledgeRoot)) {
            stream.filter(Files::isRegularFile)
                    .filter(this::isAllowedType)
                    .sorted()
                    .forEach(this::loadSingleFile);
        } catch (IOException exception) {
            throw new IllegalStateException("加载知识库失败", exception);
        }

        log.info("知识库加载完成，共 {} 个分片", chunks.size());
    }

    public List<KnowledgeChunk> search(String query, int topK) {
        if (chunks.isEmpty()) {
            return List.of();
        }

        if (embeddingClient.isAvailable()) {
            try {
                ensureEmbeddings();
                float[] queryEmbedding = embeddingClient.embed(query);
                return chunks.stream()
                        .map(chunk -> new ScoredChunk(chunk, cosineSimilarity(queryEmbedding, chunk.getEmbedding())))
                        .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                        .limit(topK)
                        .map(ScoredChunk::chunk)
                        .toList();
            } catch (Exception exception) {
                log.warn("向量检索失败，自动降级为关键词检索: {}", exception.getMessage());
            }
        }

        return chunks.stream()
                .map(chunk -> new ScoredChunk(chunk, lexicalScore(query, chunk.getContent())))
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .map(ScoredChunk::chunk)
                .toList();
    }

    private void ensureEmbeddings() {
        if (embeddingsReady.get()) {
            return;
        }
        synchronized (embeddingsReady) {
            if (embeddingsReady.get()) {
                return;
            }
            for (KnowledgeChunk chunk : chunks) {
                if (chunk.getEmbedding() == null) {
                    chunk.setEmbedding(embeddingClient.embed(chunk.getContent()));
                }
            }
            embeddingsReady.set(true);
        }
    }

    private boolean isAllowedType(Path file) {
        String filename = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return properties.getRag().getAllowedFileTypes().stream()
                .map(type -> "." + type.toLowerCase(Locale.ROOT))
                .anyMatch(filename::endsWith);
    }

    private void loadSingleFile(Path file) {
        try {
            String rawText = readFile(file);
            if (rawText == null || rawText.isBlank()) {
                return;
            }
            for (String splitChunk : splitText(rawText)) {
                chunks.add(new KnowledgeChunk(UUID.randomUUID().toString(), file.getFileName().toString(), splitChunk));
            }
        } catch (Exception exception) {
            log.warn("加载知识文件失败: {}，{}", file, exception.getMessage());
        }
    }

    private String readFile(Path file) throws IOException {
        String filename = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (filename.endsWith(".txt")) {
            return Files.readString(file, StandardCharsets.UTF_8);
        }
        if (filename.endsWith(".pdf")) {
            try (PDDocument document = Loader.loadPDF(file.toFile())) {
                return new PDFTextStripper().getText(document);
            }
        }
        return "";
    }

    private List<String> splitText(String text) {
        String normalized = text.replace("\r", "").trim();
        if (normalized.isBlank()) {
            return List.of();
        }

        int chunkSize = properties.getRag().getChunkSize();
        int overlap = properties.getRag().getChunkOverlap();
        List<String> result = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(normalized.length(), start + chunkSize);
            if (end < normalized.length()) {
                int boundary = findBoundary(normalized, start, end);
                if (boundary > start + chunkSize / 2) {
                    end = boundary;
                }
            }
            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isBlank()) {
                result.add(chunk);
            }
            if (end >= normalized.length()) {
                break;
            }
            start = Math.max(end - overlap, start + 1);
        }
        return new ArrayList<>(new LinkedHashSet<>(result));
    }

    private int findBoundary(String text, int start, int end) {
        char[] separators = {'\n', '。', '！', '？', '.', '!', '?', ' '};
        for (int index = end; index > start; index--) {
            char current = text.charAt(index - 1);
            for (char separator : separators) {
                if (current == separator) {
                    return index;
                }
            }
        }
        return end;
    }

    private double lexicalScore(String query, String content) {
        String normalizedQuery = query.replaceAll("\\s+", "");
        String normalizedContent = content.replaceAll("\\s+", "");
        double score = normalizedContent.contains(normalizedQuery) ? 20D : 0D;

        for (String token : extractTokens(query)) {
            if (normalizedContent.contains(token)) {
                score += 6D;
            }
        }

        for (String bigram : buildBigrams(normalizedQuery)) {
            if (normalizedContent.contains(bigram)) {
                score += 1.4D;
            }
        }
        return score;
    }

    private List<String> extractTokens(String query) {
        return Stream.of(query.split("[\\s,，。！？!?:：/]+"))
                .map(String::trim)
                .filter(token -> token.length() >= 2)
                .distinct()
                .toList();
    }

    private List<String> buildBigrams(String text) {
        if (text.length() < 2) {
            return List.of(text);
        }
        List<String> result = new ArrayList<>();
        for (int index = 0; index < text.length() - 1; index++) {
            result.add(text.substring(index, index + 2));
        }
        return result;
    }

    private double cosineSimilarity(float[] left, float[] right) {
        if (left == null || right == null || left.length != right.length) {
            return -1D;
        }
        double numerator = 0D;
        double leftNorm = 0D;
        double rightNorm = 0D;
        for (int index = 0; index < left.length; index++) {
            numerator += left[index] * right[index];
            leftNorm += left[index] * left[index];
            rightNorm += right[index] * right[index];
        }
        if (leftNorm == 0D || rightNorm == 0D) {
            return -1D;
        }
        return numerator / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private record ScoredChunk(KnowledgeChunk chunk, double score) {
    }
}
