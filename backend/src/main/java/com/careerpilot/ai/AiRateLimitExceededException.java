package com.careerpilot.ai;

/** Yerel hız sınırlayıcı aşıldığında veya sağlayıcı 429 döndürdüğünde (deneme hakları tükendikten
 * sonra) fırlatılır. */
public class AiRateLimitExceededException extends AiException {

    public AiRateLimitExceededException(String message) {
        super(message);
    }
}
