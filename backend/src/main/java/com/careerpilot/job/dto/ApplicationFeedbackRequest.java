package com.careerpilot.job.dto;

import com.careerpilot.job.RejectionReason;
import jakarta.validation.constraints.Size;

/** İsteğe bağlı ret gerekçesi (yalnızca REJECTED durumunda) ve şirket geri bildirimi. Gönderilen değer olduğu gibi yazılır. */
public record ApplicationFeedbackRequest(RejectionReason rejectionReason, @Size(max = 4000) String companyFeedback) {
}
