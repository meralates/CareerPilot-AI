package com.careerpilot.ai;

/** OpenRouter'dan yapılandırılan süre içinde yanıt alınamadığında (tüm deneme hakları tükendikten
 * sonra) fırlatılır. */
public class AiTimeoutException extends AiException {

    public AiTimeoutException(Throwable cause) {
        super("AI request timed out", cause);
    }
}
