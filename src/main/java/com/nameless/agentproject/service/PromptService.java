package com.nameless.agentproject.service;

import com.nameless.agentproject.config.AgentProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

@Service
public class PromptService {

    private final AgentProperties properties;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public PromptService(AgentProperties properties) {
        this.properties = properties;
    }

    public String loadMainPrompt() {
        return readPrompt(properties.getPrompts().getMainPath());
    }

    public String loadRagPrompt() {
        return readPrompt(properties.getPrompts().getRagPath());
    }

    public String loadReportPrompt() {
        return readPrompt(properties.getPrompts().getReportPath());
    }

    public String loadAnswerRenderPrompt() {
        return readPrompt(properties.getPrompts().getAnswerRenderPath());
    }

    public String loadReportRenderPrompt() {
        return readPrompt(properties.getPrompts().getReportRenderPath());
    }

    public String render(String template, Map<String, String> values) {
        String rendered = template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            rendered = rendered.replace("{" + entry.getKey() + "}", entry.getValue() == null ? "" : entry.getValue());
        }
        return rendered;
    }

    private String readPrompt(String location) {
        return cache.computeIfAbsent(location, this::loadText);
    }

    private String loadText(String location) {
        try {
            if (location.startsWith("classpath:")) {
                String path = location.substring("classpath:".length());
                ClassPathResource resource = new ClassPathResource(path);
                try (InputStream inputStream = resource.getInputStream()) {
                    return StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);
                }
            }

            Path filePath = Paths.get(location);
            if (!filePath.isAbsolute()) {
                filePath = Paths.get("").toAbsolutePath().resolve(location);
            }
            return Files.readString(filePath, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("无法加载 Prompt: " + location, exception);
        }
    }
}
