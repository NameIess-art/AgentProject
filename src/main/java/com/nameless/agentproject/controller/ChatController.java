package com.nameless.agentproject.controller;

import com.nameless.agentproject.model.ChatRequest;
import com.nameless.agentproject.model.ChatResponse;
import com.nameless.agentproject.service.AgentService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final AgentService agentService;

    public ChatController(AgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return agentService.chat(request);
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_PLAIN_VALUE)
    public StreamingResponseBody streamChat(@Valid @RequestBody ChatRequest request) {
        return outputStream -> agentService.streamChat(request, chunk -> {
            try {
                outputStream.write(chunk.getBytes(StandardCharsets.UTF_8));
                outputStream.flush();
            } catch (java.io.IOException exception) {
                throw new IllegalStateException("写入流式响应失败", exception);
            }
        });
    }
}
