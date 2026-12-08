package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** {@code proficiency} yalnızca CV metninde açıkça belirtilmişse doldurulur, aksi halde null
 * (bkz. {@link com.careerpilot.ai.prompt.CvParsingPromptV1}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LanguageItem(String name, String proficiency) {
}
