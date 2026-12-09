package com.careerpilot.job.discovery;

import java.util.List;

/** Resmî/herkese açık bir ilan kaynağı. LinkedIn bilerek yoktur: genel bir ilan arama API'si sunmaz (bkz. ADR-0007). */
public interface JobDiscoveryProvider {

    String name();

    /** Kaynaktan ilanları getirir; filtreleme çağıran tarafta yapılır. Hata durumunda {@link DiscoveryException}. */
    List<DiscoveredJob> fetch();

    record DiscoveredJob(String externalId, String company, String title, String location, Boolean remote,
            String employmentType, String url, String description, List<String> tags, String postedAt) {
    }

    class DiscoveryException extends RuntimeException {
        public DiscoveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
