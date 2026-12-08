package com.careerpilot.ai;

/** AI yanıtı beklenen JSON şemasına uymadığında (bozuk JSON veya yapısal uyumsuzluk) fırlatılır.
 * Doğrulanmamış hiçbir AI çıktısı veritabanına yazılmaz. */
public class AiResponseValidationException extends AiException {

    public AiResponseValidationException(String message) {
        super(message);
    }

    public AiResponseValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
