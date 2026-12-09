package com.careerpilot.profile.dto;

import java.util.List;

public record SkillImportResult(List<AcceptedRow> accepted, List<RowError> errors, int importedCount) {
    public record AcceptedRow(int row, SkillRequest skill) {}

    public record RowError(int row, String field, String message) {}
}
