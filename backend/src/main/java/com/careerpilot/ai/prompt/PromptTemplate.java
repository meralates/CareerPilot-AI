package com.careerpilot.ai.prompt;

import java.util.Map;

/**
 * Her AI işlemi için bağımsız, versiyonlanabilir bir prompt şablonu. {@code id}+{@code version}
 * çifti {@link com.careerpilot.ai.AiUsageLogger} ve önbellek anahtarında (ör.
 * {@code ResumeParseResult.cacheKey}) izlenir — bir prompt değiştiğinde yeni bir
 * {@code PromptTemplate} implementasyonu (yeni version) eklenir, mevcut olan değiştirilmez.
 */
public interface PromptTemplate {

    String id();

    String version();

    String renderSystemPrompt();

    String renderUserPrompt(Map<String, String> variables);
}
