package com.careerpilot.job;

/**
 * SAVED: henüz başvurulmamış, sadece kaydedilmiş ilan — gerçek başvuru istatistiklerine dahil edilmez.
 * Diğer durumlar arasında zorunlu bir geçiş sırası yoktur (bkz. proje dokümanı FR-03).
 */
public enum ApplicationStatus {
    SAVED,
    APPLIED,
    ASSESSMENT,
    INTERVIEW,
    OFFER,
    REJECTED,
    WITHDRAWN
}
