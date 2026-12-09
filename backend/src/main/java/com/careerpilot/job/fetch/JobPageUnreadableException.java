package com.careerpilot.job.fetch;

/** İlan URL'si güvenli biçimde okunamadı; kullanıcıya ilan metnini yapıştırması önerilir (HTTP 422). */
public class JobPageUnreadableException extends RuntimeException {

    public JobPageUnreadableException(String message) {
        super(message);
    }
}
