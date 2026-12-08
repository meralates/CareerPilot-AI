package com.careerpilot.ai;

/** {@code OPENROUTER_API_KEY}/{@code OPENROUTER_MODEL} boş olduğunda fırlatılır — hiçbir ağ
 * çağrısı yapılmadan önce kontrol edilir, böylece uygulamanın geri kalanı etkilenmez. */
public class AiNotConfiguredException extends AiException {

    public AiNotConfiguredException() {
        super("AI service is not configured. Set OPENROUTER_API_KEY and OPENROUTER_MODEL to enable it.");
    }
}
