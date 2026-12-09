package com.careerpilot.job;

/**
 * Bir durum değişikliğinin kaynağı. Response Rate yalnızca {@link #COMPANY_RESPONSE} kayıtlarını
 * sayar: kullanıcının kendi güncellemesi ({@link #USER_UPDATE}) ve otomatik "başvurunuz alındı"
 * bildirimleri ({@link #AUTO_ACKNOWLEDGEMENT}) gerçek işe alım geri dönüşü değildir.
 */
public enum ResponseSource {
    USER_UPDATE,
    COMPANY_RESPONSE,
    AUTO_ACKNOWLEDGEMENT
}
