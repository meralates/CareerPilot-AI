package com.careerpilot.job;

/**
 * Şirketin BELİRTTİĞİ ret gerekçesi kategorisi (kullanıcı girer). {@code UNKNOWN}: şirket gerekçe açıklamadı.
 * Boş (null) = henüz girilmedi. Sistem asla kendi başına bir gerekçe atamaz.
 */
public enum RejectionReason {
    INSUFFICIENT_EXPERIENCE,
    TECHNICAL_SKILL_GAP,
    LANGUAGE_REQUIREMENT,
    SALARY_MISMATCH,
    LOCATION_OR_WORK_MODEL,
    EDUCATION_REQUIREMENT,
    POSITION_CLOSED,
    OTHER,
    UNKNOWN
}
