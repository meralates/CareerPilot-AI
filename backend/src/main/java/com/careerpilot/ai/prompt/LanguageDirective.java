package com.careerpilot.ai.prompt;

import com.careerpilot.common.AnalysisLanguage;

/**
 * Sistem prompt'una kullanıcının analiz dili tercihini ekler. Yalnızca açıklama metinlerinin dili değişir; JSON
 * anahtarları, sabit değerler, yetkinlik adları, alıntılar ve CV metni önerileri kaynağın dilinde kalır.
 */
public final class LanguageDirective {

    private LanguageDirective() {
    }

    public static String apply(String systemPrompt, AnalysisLanguage language) {
        String name = language == AnalysisLanguage.TURKISH ? "Turkish" : "English";
        return systemPrompt + "\n\nOUTPUT LANGUAGE: " + name + ".\n"
                + "- Write every explanatory free-text value (assessments, reasons, rationales, recommendations, "
                + "descriptions, details, action and task texts, study notes) in " + name + ".\n"
                + "- Keep unchanged, in their original language: JSON keys, enum values, technology and skill names "
                + "(including any title that names a skill), company, role and project names, and every quotation "
                + "or evidence field copied from the job posting or the candidate data.\n"
                + "- Any proposed CV wording (suggested summary, suggested phrasing, contributions to emphasise) MUST "
                + "stay in the language of the candidate's existing CV text, whatever the output language is.";
    }
}
