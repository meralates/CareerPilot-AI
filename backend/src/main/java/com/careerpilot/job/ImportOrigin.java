package com.careerpilot.job;

/** Kaydın nereden geldiği; hiçbiri ilanı otomatik olarak "başvurulmuş" yapmaz (Application ayrı kayıttır). */
public enum ImportOrigin {
    MANUAL,
    SMART_IMPORT,
    BULK_IMPORT,
    DISCOVERY,
    /** Dashboard AI Job Analyzer: analiz edildi, kullanıcı henüz kaydetmedi (draft). */
    OPPORTUNITY
}
