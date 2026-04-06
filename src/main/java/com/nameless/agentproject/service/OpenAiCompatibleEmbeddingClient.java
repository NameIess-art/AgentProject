package com.nameless.agentproject.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nameless.agentproject.config.AgentProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OpenAiCompatibleEmbeddingClient {

    private final AgentProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    public OpenAiCompatibleEmbeddingClient(AgentProperties properties) {
        this.properties = properties;
    }

    public boolean isAvailable() {
        return StringUtils.hasText(properties.getLlm().getApiKey());
    }

    public float[] embed(String text) {
        if (!isAvailable()) {
            throw new IllegalStateException("未配置 DASHSCOPE_API_KEY，无法计算向量");
        }

        try {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", properties.getLlm().getEmbeddingModel());
            requestBody.put("input", text);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getLlm().getBaseUrl() + "/embeddings"))
                    .timeout(Duration.ofSeconds(120))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + properties.getLlm().getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("Embedding 调用失败，HTTP " + response.statusCode() + "，响应：" + response.body());
            }

            JsonNode embeddingNode = objectMapper.readTree(response.body()).path("data").path(0).path("embedding");
            if (!embeddingNode.isArray() || embeddingNode.isEmpty()) {
                throw new IllegalStateException("Embedding 返回为空: " + response.body());
            }

            float[] values = new float[embeddingNode.size()];
            for (int index = 0; index < embeddingNode.size(); index++) {
                values[index] = (float) embeddingNode.get(index).asDouble();
            }
            return values;
        } catch (IOException exception) {
            throw new IllegalStateException("调用 Embedding 失败", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("调用 Embedding 被中断", exception);
        }
    }
}
