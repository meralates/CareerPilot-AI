package com.careerpilot.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code application.yml}'deki {@code openrouter.*} anahtarlarına bağlanır. {@code apiKey} ve
 * {@code model} ortam değişkeninden gelmedikçe boş kalır — kaynak kodda hiçbir varsayılan
 * kimlik bilgisi veya model adı tutulmaz (bkz. CLAUDE.md).
 */
@ConfigurationProperties(prefix = "openrouter")
public class OpenRouterProperties {

    private String apiKey = "";
    private String model = "";
    private String baseUrl = "https://openrouter.ai/api/v1";
    private int timeoutSeconds = 30;
    private int maxRetries = 2;
    private int maxInputTokens = 4000;
    private int maxOutputTokens = 2000;
    private int rateLimitPerMinute = 10;
    // Düşük (ama sıfır olmayan) bir değer, çıkarma/eşleştirme görevlerinde run-to-run
    // tutarlılığını artırır — ancak sağlayıcı tarafındaki örnekleme/donanım farkları nedeniyle
    // LLM çıktısının tamamen deterministik olduğu ASLA iddia edilmez (bkz. docs/CHALLENGES.md).
    private double temperature = 0.2;

    public boolean isConfigured() {
        return !apiKey.isBlank() && !model.isBlank();
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public int getMaxInputTokens() {
        return maxInputTokens;
    }

    public void setMaxInputTokens(int maxInputTokens) {
        this.maxInputTokens = maxInputTokens;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(int maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    public int getRateLimitPerMinute() {
        return rateLimitPerMinute;
    }

    public void setRateLimitPerMinute(int rateLimitPerMinute) {
        this.rateLimitPerMinute = rateLimitPerMinute;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }
}
