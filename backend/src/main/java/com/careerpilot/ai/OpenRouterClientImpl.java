package com.careerpilot.ai;

import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * {@code chat/completions} için OpenAI-uyumlu OpenRouter çağrısı. Ham istek/yanıt gövdesi
 * hiçbir zaman loglanmaz (bkz. {@link AiUsageLogger}) — yalnızca metadata.
 */
@Component
public class OpenRouterClientImpl implements OpenRouterClient {

    private static final Logger log = LoggerFactory.getLogger(OpenRouterClientImpl.class);
    /** Kaba tahmin: ~4 karakter ≈ 1 token (gerçek tokenizer'a bağımlılık eklemeden sınır uygulamak için). */
    private static final int CHARS_PER_TOKEN_ESTIMATE = 4;
    private static final long MAX_BACKOFF_SECONDS = 10;

    private final RestClient restClient;
    private final OpenRouterProperties properties;
    private final RateLimiter rateLimiter;
    private final AiUsageLogger usageLogger;
    private final ObjectMapper objectMapper;

    public OpenRouterClientImpl(
            RestClient openRouterRestClient,
            OpenRouterProperties properties,
            RateLimiter rateLimiter,
            AiUsageLogger usageLogger,
            ObjectMapper objectMapper) {
        this.restClient = openRouterRestClient;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.usageLogger = usageLogger;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiCompletionResult complete(AiCompletionRequest request) {
        if (!properties.isConfigured()) {
            throw new AiNotConfiguredException();
        }
        if (!rateLimiter.tryAcquire(properties.getRateLimitPerMinute())) {
            throw new AiRateLimitExceededException(
                    "Local rate limit exceeded (" + properties.getRateLimitPerMinute() + " requests/minute)");
        }

        String userPrompt = truncateToTokenBudget(request.userPrompt(), properties.getMaxInputTokens());
        long startedAt = System.currentTimeMillis();
        AiException lastFailure = null;

        int totalAttempts = properties.getMaxRetries() + 1;
        for (int attempt = 1; attempt <= totalAttempts; attempt++) {
            try {
                int maxOutputTokens = request.maxOutputTokens() != null
                        ? Math.max(request.maxOutputTokens(), properties.getMaxOutputTokens())
                        : properties.getMaxOutputTokens();
                String rawResponse = callOnce(request.systemPrompt(), userPrompt, maxOutputTokens);
                AiCompletionResult result = parseResponse(rawResponse);
                usageLogger.logSuccess(request.module(), request.promptId(), request.promptVersion(),
                        result.modelUsed(), result.inputTokens(), result.outputTokens(),
                        System.currentTimeMillis() - startedAt, false);
                return result;
            } catch (HttpClientErrorException.TooManyRequests ex) {
                lastFailure = new AiRateLimitExceededException("OpenRouter rate limit reached (HTTP 429)");
                if (attempt < totalAttempts) {
                    sleepBeforeRetry(attempt, ex.getResponseHeaders() == null
                            ? null
                            : ex.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER));
                }
            } catch (HttpClientErrorException ex) {
                // Diğer 4xx hataları (geçersiz anahtar, kota, bozuk istek) tekrar denenmez.
                usageLogger.logFailure(request.module(), request.promptId(), request.promptVersion(),
                        properties.getModel(), System.currentTimeMillis() - startedAt,
                        "PROVIDER_4XX_" + ex.getStatusCode().value());
                throw new AiProviderException("AI provider rejected the request (status " + ex.getStatusCode().value() + ")", ex);
            } catch (HttpServerErrorException ex) {
                lastFailure = new AiProviderException("AI provider error (status " + ex.getStatusCode().value() + ")", ex);
                if (attempt < totalAttempts) {
                    sleepBeforeRetry(attempt, null);
                }
            } catch (ResourceAccessException ex) {
                lastFailure = new AiTimeoutException(ex);
                if (attempt < totalAttempts) {
                    sleepBeforeRetry(attempt, null);
                }
            }
        }

        usageLogger.logFailure(request.module(), request.promptId(), request.promptVersion(),
                properties.getModel(), System.currentTimeMillis() - startedAt, lastFailure.getClass().getSimpleName());
        throw lastFailure;
    }

    private String callOnce(String systemPrompt, String userPrompt, int maxOutputTokens) {
        Map<String, Object> body = Map.of(
                "model", properties.getModel(),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)),
                "max_tokens", maxOutputTokens,
                "temperature", properties.getTemperature(),
                "response_format", Map.of("type", "json_object"));

        return restClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
    }

    private AiCompletionResult parseResponse(String rawResponse) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            String content = root.path("choices").path(0).path("message").path("content").asText(null);
            if (content == null) {
                throw new AiProviderException("Unexpected response shape from AI provider (no message content)");
            }
            if ("length".equals(root.path("choices").path(0).path("finish_reason").asText(null))) {
                // Çıktı token sınırında kesildi: yarım JSON'u şema hatası gibi göstermek yerine nedeni söyle.
                throw new AiResponseValidationException(
                        "The AI response was cut off because it reached the output size limit. "
                                + "Try again, or raise OPENROUTER_MAX_OUTPUT_TOKENS.");
            }
            int inputTokens = root.path("usage").path("prompt_tokens").asInt(0);
            int outputTokens = root.path("usage").path("completion_tokens").asInt(0);
            String modelUsed = root.path("model").asText(properties.getModel());
            return new AiCompletionResult(content, inputTokens, outputTokens, modelUsed);
        } catch (AiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiProviderException("Could not parse AI provider response envelope", ex);
        }
    }

    private String truncateToTokenBudget(String text, int maxInputTokens) {
        int maxChars = maxInputTokens * CHARS_PER_TOKEN_ESTIMATE;
        if (text == null || text.length() <= maxChars) {
            return text;
        }
        log.info("Truncating AI input from {} to {} characters to respect maxInputTokens", text.length(), maxChars);
        return text.substring(0, maxChars);
    }

    private void sleepBeforeRetry(int attempt, String retryAfterHeader) {
        long seconds = parseRetryAfter(retryAfterHeader).orElse((long) Math.min(MAX_BACKOFF_SECONDS, Math.pow(2, attempt)));
        try {
            Thread.sleep(Math.min(seconds, MAX_BACKOFF_SECONDS) * 1000L);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private java.util.Optional<Long> parseRetryAfter(String header) {
        if (header == null) {
            return java.util.Optional.empty();
        }
        try {
            return java.util.Optional.of(Long.parseLong(header.trim()));
        } catch (NumberFormatException ex) {
            return java.util.Optional.empty();
        }
    }
}
