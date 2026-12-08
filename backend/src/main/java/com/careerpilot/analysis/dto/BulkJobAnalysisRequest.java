package com.careerpilot.analysis.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BulkJobAnalysisRequest(@NotEmpty List<Long> jobPostingIds) {
}
