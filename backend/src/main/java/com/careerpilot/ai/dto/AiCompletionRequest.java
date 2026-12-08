package com.careerpilot.ai.dto;

/**
 * {@code module}/{@code promptId}/{@code promptVersion} yalnızca loglama/takip amaçlıdır —
 * {@link com.careerpilot.ai.OpenRouterClient} bu alanların iş anlamını bilmez, sadece
 * {@link com.careerpilot.ai.AiUsageLogger}'a aktarır.
 */
public record AiCompletionRequest(
        String module,
        String promptId,
        String promptVersion,
        String systemPrompt,
        String userPrompt) {
}
