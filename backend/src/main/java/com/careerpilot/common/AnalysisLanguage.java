package com.careerpilot.common;

/** AI açıklamalarının dili (kullanıcı tercihi). Arayüz dili bundan etkilenmez. */
public enum AnalysisLanguage {
    ENGLISH, TURKISH;

    /** Önbellek anahtarı eki; İngilizce (varsayılan) için boştur, böylece mevcut anahtarlar değişmez. */
    public String cacheSuffix() {
        return this == ENGLISH ? "" : "|lang=" + name();
    }
}
