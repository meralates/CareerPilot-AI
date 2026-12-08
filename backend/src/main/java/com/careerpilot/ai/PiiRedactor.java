package com.careerpilot.ai;

import java.util.regex.Pattern;

/**
 * AI sağlayıcısına gönderilmeden önce metinden e-posta ve telefon numarası benzeri dizileri
 * temizler. Bu, regex tabanlı ve en iyi çaba (best-effort) bir önlemdir — serbest metin
 * adresleri güvenilir biçimde tespit edilemez (bkz. docs/CHALLENGES.md). İkinci savunma
 * katmanı: çıkarım şeması ({@code schema} paketi) hiçbir kişisel iletişim alanı içermez, bu
 * yüzden sızan bir parça olsa bile AI çıktısında saklanacak bir yer bulamaz.
 */
public final class PiiRedactor {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    private static final Pattern PHONE = Pattern.compile("(\\+?\\d[\\d\\s().-]{7,}\\d)");

    private PiiRedactor() {
    }

    public static String redact(String text) {
        if (text == null) {
            return null;
        }
        String withoutEmails = EMAIL.matcher(text).replaceAll("[REDACTED_EMAIL]");
        return PHONE.matcher(withoutEmails).replaceAll("[REDACTED_PHONE]");
    }
}
