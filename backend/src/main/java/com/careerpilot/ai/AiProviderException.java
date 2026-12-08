package com.careerpilot.ai;

/** Sağlayıcı (OpenRouter) beklenmeyen bir hata durum kodu döndürdüğünde fırlatılır. Mesaj
 * yalnızca durum kodunu içerir — ham yanıt gövdesi hiçbir zaman taşınmaz. */
public class AiProviderException extends AiException {

    public AiProviderException(String message) {
        super(message);
    }

    public AiProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
