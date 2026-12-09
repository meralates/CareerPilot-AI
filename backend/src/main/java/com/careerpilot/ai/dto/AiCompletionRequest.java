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
        String userPrompt,
        Integer maxOutputTokens) {

    /** Varsayılan çıktı token bütçesiyle (OPENROUTER_MAX_OUTPUT_TOKENS) istek. */
    public AiCompletionRequest(
            String module, String promptId, String promptVersion, String systemPrompt, String userPrompt) {
        this(module, promptId, promptVersion, systemPrompt, userPrompt, null);
    }
}
