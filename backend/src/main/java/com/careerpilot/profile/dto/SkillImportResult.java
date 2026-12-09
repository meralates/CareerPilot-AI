package com.careerpilot.profile.dto;

import java.util.List;

public record SkillImportResult(
        List<AcceptedRow> accepted, List<RowError> errors, List<DuplicateRow> duplicates, int importedCount) {
    /** Zaten var olan bir yetkinlik: mevcut kayıt korunur, içe aktarma satırı atlanır; iki değer gösterilir. */
    public record DuplicateRow(
            int row, String name, String existingCategory, short existingLevel,
            String importedCategory, short importedLevel) {}

    public record AcceptedRow(int row, SkillRequest skill) {}

    public record RowError(int row, String field, String message) {}
}
