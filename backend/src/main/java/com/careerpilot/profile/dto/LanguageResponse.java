package com.careerpilot.profile.dto;

import com.careerpilot.profile.Language;
import com.careerpilot.profile.LanguageProficiency;

public record LanguageResponse(Long id, String name, LanguageProficiency proficiency) {

    public static LanguageResponse from(Language language) {
        return new LanguageResponse(language.getId(), language.getName(), language.getProficiency());
    }
}
