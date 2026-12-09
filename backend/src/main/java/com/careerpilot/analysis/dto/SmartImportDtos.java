package com.careerpilot.analysis.dto;

import com.careerpilot.job.dto.JobPostingRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Smart Job Import istek/yanıt tipleri. */
public final class SmartImportDtos {

    private SmartImportDtos() {
    }

    public record ExtractRequest(@NotBlank @Size(max = 30000) String text, @Size(max = 500) String url) {
    }

    /** Önizleme: kaydedilmemiştir; {@code missingFields} ilanda belirtilmeyen (uydurulmayan) alanlardır. */
    public record ExtractPreview(
            String company, String position, String location, String workMode, String employmentType,
            String seniority, String experienceRequirements, String deadline, List<String> technicalRequirements,
            String source, String url, String fullText,
            List<String> missingFields, List<String> warnings, Long duplicateJobId, boolean cached, String modelUsed) {
    }

    public record SaveRequest(@NotNull @Valid JobPostingRequest job, boolean analyze) {
    }

    /** {@code analysis} yalnızca "Save & Analyze" ve AI başarılıysa dolu; hata olsa da ilan kaydedilmiştir. */
    public record SaveResponse(
            com.careerpilot.job.dto.JobPostingResponse job, JobAnalysisResponse analysis, String analysisError) {
    }
}
