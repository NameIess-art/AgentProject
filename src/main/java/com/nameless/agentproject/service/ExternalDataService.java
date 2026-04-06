package com.nameless.agentproject.service;

import com.nameless.agentproject.config.AgentProperties;
import com.nameless.agentproject.model.ExternalRecord;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ExternalDataService {

    private static final Logger log = LoggerFactory.getLogger(ExternalDataService.class);

    private final AgentProperties properties;
    private final Map<String, Map<String, ExternalRecord>> records = new HashMap<>();
    private final Set<String> months = new TreeSet<>(Comparator.naturalOrder());

    public ExternalDataService(AgentProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void load() {
        Path filePath = Paths.get(properties.getRag().getExternalDataPath());
        if (!filePath.isAbsolute()) {
            filePath = Paths.get("").toAbsolutePath().resolve(filePath);
        }

        if (!Files.exists(filePath)) {
            log.warn("外部数据文件不存在: {}", filePath);
            return;
        }

        try {
            List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
            for (int index = 1; index < lines.size(); index++) {
                List<String> columns = parseCsvLine(lines.get(index));
                if (columns.size() < 6) {
                    continue;
                }
                ExternalRecord record = new ExternalRecord(
                        unquote(columns.get(0)),
                        unquote(columns.get(1)),
                        unquote(columns.get(2)),
                        unquote(columns.get(3)),
                        unquote(columns.get(4)),
                        unquote(columns.get(5))
                );
                records.computeIfAbsent(record.userId(), key -> new HashMap<>()).put(record.month(), record);
                months.add(record.month());
            }
        } catch (IOException exception) {
            throw new IllegalStateException("加载外部 CSV 数据失败", exception);
        }
    }

    public Optional<ExternalRecord> find(String userId, String month) {
        return Optional.ofNullable(records.getOrDefault(userId, Map.of()).get(month));
    }

    public String latestMonth() {
        return months.isEmpty() ? "2025-12" : months.stream().max(String::compareTo).orElse("2025-12");
    }

    private static List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int index = 0; index < line.length(); index++) {
            char currentChar = line.charAt(index);
            if (currentChar == '"') {
                inQuotes = !inQuotes;
                current.append(currentChar);
                continue;
            }
            if (currentChar == ',' && !inQuotes) {
                result.add(current.toString());
                current.setLength(0);
                continue;
            }
            current.append(currentChar);
        }
        result.add(current.toString());
        return result;
    }

    private static String unquote(String value) {
        return value == null ? "" : value.strip().replaceAll("^\"|\"$", "");
    }
}
