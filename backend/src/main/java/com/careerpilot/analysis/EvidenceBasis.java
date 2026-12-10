package com.careerpilot.analysis;

/** Bir gereksinim eşleşmesinin hangi tür kanıta dayandığı — doğrudan deneyim, öz değerlendirme ve ilişkili teknoloji ayrı tutulur. */
public enum EvidenceBasis {
    /** CV, iş deneyimi veya portföy metninde doğrudan geçiyor. */
    DIRECT,
    /** Yalnızca kullanıcının yetkinlik envanterine girdiği seviye var. */
    SELF_RATED,
    /** Yalnızca ilişkili (ama aynı olmayan) bir teknolojiye dair kanıt var. */
    RELATED,
    /** Kanıt yok. */
    NONE
}
