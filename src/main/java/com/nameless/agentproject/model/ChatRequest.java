package com.nameless.agentproject.model;

import jakarta.validation.constraints.NotBlank;

public record ChatRequest(String sessionId, @NotBlank(message = "message 涓嶈兘涓虹┖") String message) {
}

