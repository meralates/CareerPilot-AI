package com.careerpilot.ai.dto;

public record AiCompletionResult(String content, int inputTokens, int outputTokens, String modelUsed) {
}
