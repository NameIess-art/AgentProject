package com.nameless.agentproject.service;

import com.nameless.agentproject.config.AgentProperties;
import com.nameless.agentproject.model.ChatMessage;
import com.nameless.agentproject.model.KnowledgeChunk;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;

@Service
public class RagService {

    private final AgentProperties properties;
    private final PromptService promptService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final OpenAiCompatibleChatClient chatClient;

    public RagService(
            AgentProperties properties,
            PromptService promptService,
            KnowledgeBaseService knowledgeBaseService,
            OpenAiCompatibleChatClient chatClient
    ) {
        this.properties = properties;
        this.promptService = promptService;
        this.knowledgeBaseService = knowledgeBaseService;
        this.chatClient = chatClient;
    }

    public String summarize(String query) {
        String context = retrieveContext(query);
        if (context.isBlank()) {
            return "我暂时没有从知识库中检索到足够相关的信息。";
        }

        if (!chatClient.isAvailable()) {
            return simplifyContext(context);
        }

        String prompt = promptService.render(promptService.loadRagPrompt(), Map.of(
                "input", query,
                "context", context
        ));
        return chatClient.chat(List.of(ChatMessage.user(prompt)));
    }

    public void streamSummarize(String query, Consumer<String> chunkConsumer) {
        String context = retrieveContext(query);
        if (context.isBlank()) {
            chunkConsumer.accept("我暂时没有从知识库中检索到足够相关的信息。");
            return;
        }

        if (!chatClient.isAvailable()) {
            streamText(simplifyContext(context), chunkConsumer);
            return;
        }

        String prompt = promptService.render(promptService.loadRagPrompt(), Map.of(
                "input", query,
                "context", context
        ));
        chatClient.chatStream(List.of(ChatMessage.user(prompt)), chunkConsumer);
    }

    public String retrieveContext(String query) {
        List<KnowledgeChunk> chunks = knowledgeBaseService.search(query, properties.getRag().getTopK());
        if (chunks.isEmpty()) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (KnowledgeChunk chunk : chunks) {
            builder.append("【参考资料").append(index++).append("】")
                    .append(" 参考内容：").append(chunk.getContent())
                    .append(" | 来源：").append(chunk.getSource())
                    .append("\n");
        }
        return builder.toString().trim();
    }

    private String simplifyContext(String context) {
        String[] lines = context.split("\n");
        Map<String, String> merged = new LinkedHashMap<>();
        for (String line : lines) {
            int sourceIndex = line.lastIndexOf("| 来源：");
            if (sourceIndex > 0) {
                merged.putIfAbsent(line.substring(sourceIndex + 5).trim(), line.substring(0, sourceIndex).trim());
            }
        }
        return String.join("\n", merged.values());
    }

    private void streamText(String text, Consumer<String> chunkConsumer) {
        for (int index = 0; index < text.length(); index += 16) {
            int end = Math.min(text.length(), index + 16);
            chunkConsumer.accept(text.substring(index, end));
        }
    }
}
