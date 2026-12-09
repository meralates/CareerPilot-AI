package com.careerpilot.analysis.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Kullanıcının seçtiği ilanları sırayla analiz eder (ücretli AI çağrıları). */
public final class AnalyzeSelectedDtos {

    private AnalyzeSelectedDtos() {
    }

    public record Request(@NotEmpty @Size(max = 10) List<Long> jobPostingIds) {
    }

    public record ItemResult(Long jobPostingId, boolean success, String error) {
    }

    public record Response(int requested, int succeeded, int failed, List<ItemResult> results) {
    }
}
