package com.careerpilot.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * AI çağrılarının kullanım/performans metriklerini loglar. Prompt/CV içeriği, AI yanıtı veya
 * API anahtarı hiçbir koşulda bu logger'a verilmemelidir — yalnızca metadata (model, prompt
 * sürümü, token sayıları, gecikme, sonuç) loglanır.
 */
@Component
public class AiUsageLogger {

    private static final Logger log = LoggerFactory.getLogger("com.careerpilot.ai.usage");

    public void logSuccess(String module, String promptId, String promptVersion, String model,
            int inputTokens, int outputTokens, long latencyMs, boolean cacheHit) {
        log.info(
                "module={} promptId={} promptVersion={} model={} inputTokens={} outputTokens={} "
                        + "latencyMs={} cacheHit={} result=SUCCESS",
                module, promptId, promptVersion, model, inputTokens, outputTokens, latencyMs, cacheHit);
    }

    public void logFailure(String module, String promptId, String promptVersion, String model,
            long latencyMs, String failureType) {
        log.warn(
                "module={} promptId={} promptVersion={} model={} latencyMs={} result=FAILURE failureType={}",
                module, promptId, promptVersion, model, latencyMs, failureType);
    }
}
