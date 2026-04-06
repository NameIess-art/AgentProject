package com.nameless.agentproject.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nameless.agentproject.config.AgentProperties;
import com.nameless.agentproject.model.ChatMessage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OpenAiCompatibleChatClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleChatClient.class);

    private final AgentProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    public OpenAiCompatibleChatClient(AgentProperties properties) {
        this.properties = properties;
    }

    public boolean isAvailable() {
        return StringUtils.hasText(properties.getLlm().getApiKey());
    }

    public String chat(List<ChatMessage> messages) {
        if (!isAvailable()) {
            throw new IllegalStateException("未配置 DASHSCOPE_API_KEY，无法调用大模型");
        }

        try {
            HttpRequest request = buildChatRequest(messages, false);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("大模型调用失败，HTTP " + response.statusCode() + "，响应：" + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull()) {
                throw new IllegalStateException("大模型返回内容为空: " + response.body());
            }
            return contentNode.asText();
        } catch (IOException exception) {
            log.error("调用大模型失败", exception);
            throw new IllegalStateException("调用大模型失败", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("调用大模型被中断", exception);
        }
    }

    public void chatStream(List<ChatMessage> messages, Consumer<String> chunkConsumer) {
        if (!isAvailable()) {
            throw new IllegalStateException("未配置 DASHSCOPE_API_KEY，无法调用大模型");
        }

        try {
            HttpRequest request = buildChatRequest(messages, true);
            HttpResponse<java.io.InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() >= 400) {
                String errorBody = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
                throw new IllegalStateException("大模型流式调用失败，HTTP " + response.statusCode() + "，响应：" + errorBody);
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank() || !line.startsWith("data:")) {
                        continue;
                    }

                    String payload = line.substring(5).trim();
                    if ("[DONE]".equals(payload)) {
                        break;
                    }

                    JsonNode root = objectMapper.readTree(payload);
                    JsonNode deltaNode = root.path("choices").path(0).path("delta").path("content");
                    if (deltaNode.isTextual()) {
                        String chunk = deltaNode.asText();
                        if (!chunk.isEmpty()) {
                            chunkConsumer.accept(chunk);
                        }
                        continue;
                    }

                    JsonNode messageNode = root.path("choices").path(0).path("message").path("content");
                    if (messageNode.isTextual()) {
                        String chunk = messageNode.asText();
                        if (!chunk.isEmpty()) {
                            chunkConsumer.accept(chunk);
                        }
                    }
                }
            }
        } catch (IOException exception) {
            log.error("流式调用大模型失败", exception);
            throw new IllegalStateException("流式调用大模型失败", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("流式调用大模型被中断", exception);
        }
    }

    private HttpRequest buildChatRequest(List<ChatMessage> messages, boolean stream) throws IOException {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", properties.getLlm().getChatModel());
        requestBody.put("temperature", properties.getLlm().getTemperature());
        requestBody.put("stream", stream);
        requestBody.put("messages", messages.stream().map(message -> {
            Map<String, String> item = new HashMap<>();
            item.put("role", message.role());
            item.put("content", message.content());
            return item;
        }).toList());

        return HttpRequest.newBuilder()
                .uri(URI.create(properties.getLlm().getBaseUrl() + "/chat/completions"))
                .timeout(Duration.ofSeconds(180))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + properties.getLlm().getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                .build();
    }
}
