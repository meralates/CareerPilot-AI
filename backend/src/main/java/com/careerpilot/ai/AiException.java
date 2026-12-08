package com.careerpilot.ai;

/** AI altyapısındaki tüm hataların temel sınıfı. Hiçbir alt sınıf mesajında ham sağlayıcı
 * yanıtı, prompt içeriği veya API anahtarı taşımamalıdır. */
public abstract class AiException extends RuntimeException {

    protected AiException(String message) {
        super(message);
    }

    protected AiException(String message, Throwable cause) {
        super(message, cause);
    }
}
