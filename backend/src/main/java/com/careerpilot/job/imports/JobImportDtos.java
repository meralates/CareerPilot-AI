package com.careerpilot.job.imports;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** Toplu içe aktarma (Bulk Job Import) istek/yanıt tipleri. */
public final class JobImportDtos {

    private JobImportDtos() {
    }

    public record ImportRequest(@NotBlank String format, @NotBlank String content, Boolean includeDuplicates) {
    }

    public enum RowStatus { VALID, INVALID, DUPLICATE }

    public record PreviewRow(int rowNumber, RowStatus status, String company, String position, String location,
            List<String> errors, String duplicateOf) {
    }

    public record PreviewResponse(int totalRows, int validCount, int invalidCount, int duplicateCount, List<PreviewRow> rows) {
    }

    public record CreatedRow(int rowNumber, Long id, String company, String position) {
    }

    public record SkippedRow(int rowNumber, String company, String position, String reason) {
    }

    public record FailedRow(int rowNumber, List<String> errors) {
    }

    /** Hiçbir ilan için otomatik analiz başlatılmaz; {@code analysisStarted} her zaman false'tur. */
    public record CommitResponse(int totalRows, int createdCount, int skippedDuplicateCount, int failedCount,
            List<CreatedRow> created, List<SkippedRow> skippedDuplicates, List<FailedRow> failed, boolean analysisStarted) {
    }
}
