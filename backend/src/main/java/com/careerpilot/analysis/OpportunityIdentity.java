package com.careerpilot.analysis;

import com.careerpilot.job.JobPosting;
import com.careerpilot.job.imports.JobImportService;

/**
 * "Aynı fırsat" kimliği: şirket + pozisyon + lokasyon. Aynı ilanın hafif farklı metinlerle oluşan kayıtları listelerde
 * ve kariyer önerilerinde bir kez sayılır (kayıtlar silinmez). Şirket/pozisyon bilinmiyorsa kayıtlar birleştirilmez.
 */
public final class OpportunityIdentity {

    public static final String UNKNOWN_COMPANY = "Company not stated";
    public static final String UNKNOWN_POSITION = "Position not stated";

    private OpportunityIdentity() {
    }

    public static String key(JobPosting posting) {
        if (UNKNOWN_COMPANY.equals(posting.getCompany()) || UNKNOWN_POSITION.equals(posting.getPosition())) {
            return "posting:" + posting.getId();
        }
        return JobImportService.identityKey(posting.getCompany(), posting.getPosition(), posting.getLocation());
    }
}
