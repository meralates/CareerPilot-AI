package com.careerpilot.profile;

import com.careerpilot.profile.dto.SkillImportResult;
import com.careerpilot.profile.dto.SkillImportResult.AcceptedRow;
import com.careerpilot.profile.dto.SkillImportResult.DuplicateRow;
import com.careerpilot.profile.dto.SkillImportResult.RowError;
import com.careerpilot.profile.dto.SkillRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import java.io.IOException;
import java.net.URI;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillImportService {

    private static final int MAX_ROWS = 500;
    private static final int MAX_JSON_LENGTH = 1_000_000;

    private final ObjectReader documentReader;
    private final ObjectReader skillReader;
    private final Validator validator;
    private final ProfileService profiles;
    private final SkillRepository skills;
    private final SkillService skillService;
    private final EntityManager entityManager;

    public SkillImportService(ObjectMapper mapper, Validator validator, ProfileService profiles,
            SkillRepository skills, SkillService skillService, EntityManager entityManager) {
        this.documentReader = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
        this.skillReader = mapper.readerFor(SkillRequest.class)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
        this.validator = validator;
        this.profiles = profiles;
        this.skills = skills;
        this.skillService = skillService;
        this.entityManager = entityManager;
    }

    @Transactional
    public SkillImportResult importSkills(String json, boolean preview, List<Integer> rows) {
        if (json == null || json.isBlank() || json.length() > MAX_JSON_LENGTH) {
            return documentError("Provide JSON of at most 1,000,000 characters.");
        }
        JsonNode document;
        try {
            document = documentReader.readTree(json);
        } catch (JsonProcessingException e) {
            return documentError("Invalid JSON. Provide an array of skill objects.");
        }
        if (document == null || !document.isArray() || document.isEmpty() || document.size() > MAX_ROWS) {
            return documentError("Provide a JSON array with 1 to " + MAX_ROWS + " skills.");
        }

        if (!preview) {
            // PostgreSQL allows readers while serializing the duplicate check against skill writes.
            entityManager.createNativeQuery("LOCK TABLE skill IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
        }
        UserProfile profile = preview ? profiles.findProfile().orElse(null) : profiles.getOrCreateProfile();
        List<Skill> existing = profile == null ? List.of() : skills.findByUserProfileIdOrderByNameAsc(profile.getId());
        Map<String, Skill> existingByName = new HashMap<>();
        existing.forEach(skill -> existingByName.put(nameKey(skill.getName()), skill));
        Set<String> seenInImport = new HashSet<>();
        List<DuplicateRow> duplicates = new ArrayList<>();
        List<AcceptedRow> accepted = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();
        Set<Integer> selectedRows = rows == null ? Set.of() : new HashSet<>(rows);
        int row = 0;
        for (JsonNode input : document) {
            row++;
            if (!preview && rows != null && !selectedRows.contains(row)) {
                continue;
            }
            SkillRequest request = validate(input, row, errors);
            if (request == null) {
                continue;
            }
            String key = nameKey(request.name());
            Skill current = existingByName.get(key);
            if (current != null) {
                // Mevcut kayıt asla ezilmez; kullanıcıya mevcut ve yeni değer gösterilir.
                duplicates.add(new DuplicateRow(row, request.name(), current.getCategory(), current.getCurrentLevel(),
                        request.category(), request.currentLevel()));
                continue;
            }
            if (!seenInImport.add(key)) {
                errors.add(new RowError(row, "name", "This skill name appears earlier in the import file."));
                continue;
            }
            accepted.add(new AcceptedRow(row, request));
        }
        if (!preview) {
            accepted.forEach(entry -> skillService.saveNew(profile, entry.skill()));
        }
        return new SkillImportResult(accepted, errors, duplicates, preview ? 0 : accepted.size());
    }

    private SkillRequest validate(JsonNode input, int row, List<RowError> errors) {
        if (!input.isObject()) {
            errors.add(new RowError(row, "", "Expected a skill object."));
            return null;
        }
        int initialErrors = errors.size();
        for (String field : List.of("currentLevel", "targetLevel")) {
            if ("targetLevel".equals(field) && (input.path(field).isMissingNode() || input.path(field).isNull())) {
                continue; // targetLevel isteğe bağlı: yalnızca öğrenme hedefi verisi için.
            }
            if (!input.path(field).isIntegralNumber() || !input.path(field).canConvertToInt()
                    || input.path(field).intValue() < 0 || input.path(field).intValue() > 5) {
                errors.add(new RowError(row, field, "Use a whole number from 0 to 5."));
            }
        }
        for (String field : List.of("name", "category", "learningStatus", "learningGoal", "notes", "targetDate")) {
            validateText(input, row, field, field, errors);
        }
        JsonNode date = input.path("targetDate");
        if (date.isTextual()) {
            try {
                if (!date.textValue().matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")
                        || LocalDate.parse(date.textValue()).getYear() < 1) {
                    throw new IllegalArgumentException();
                }
            } catch (DateTimeException | IllegalArgumentException e) {
                errors.add(new RowError(row, "targetDate", "Use a valid date in YYYY-MM-DD format."));
            }
        }
        JsonNode resources = input.path("resources");
        if (resources.isArray()) {
            for (int i = 0; i < resources.size(); i++) {
                JsonNode resource = resources.get(i);
                String path = "resources[" + i + "]";
                if (!resource.isObject()) {
                    errors.add(new RowError(row, path, "Expected a resource object."));
                    continue;
                }
                for (String field : List.of("title", "url", "notes")) {
                    validateText(resource, row, path + "." + field, field, errors);
                }
                if (resource.path("url").isTextual() && !validResourceUrl(resource.path("url").textValue())) {
                    errors.add(new RowError(row, path + ".url", "Use an absolute HTTP or HTTPS URL."));
                }
            }
        } else if (!resources.isMissingNode() && !resources.isNull()) {
            errors.add(new RowError(row, "resources", "Expected an array of learning resources."));
        }
        if (errors.size() != initialErrors) {
            return null;
        }

        SkillRequest request;
        try {
            request = skillReader.readValue(input);
        } catch (JsonMappingException e) {
            String field = e.getPath().stream()
                    .map(part -> part.getFieldName() == null ? "[" + part.getIndex() + "]" : part.getFieldName())
                    .collect(Collectors.joining(".")).replace(".[", "[");
            errors.add(new RowError(row, field, "Invalid or unsupported value. Check the import format."));
            return null;
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the parsed skill", e);
        }
        validator.validate(request).stream()
                .sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .forEach(violation -> errors.add(new RowError(row, violation.getPropertyPath().toString(), violation.getMessage())));
        return errors.size() == initialErrors ? request : null;
    }

    private static void validateText(JsonNode input, int row, String path, String field, List<RowError> errors) {
        JsonNode value = input.path(field);
        if (!value.isMissingNode() && !value.isNull()
                && (!value.isTextual() || value.textValue().indexOf(0) >= 0)) {
            errors.add(new RowError(row, path, "Expected valid text."));
        }
    }

    private static boolean validResourceUrl(String value) {
        if (value.isEmpty()) {
            return true;
        }
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null && ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String nameKey(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private static SkillImportResult documentError(String message) {
        return new SkillImportResult(List.of(), List.of(new RowError(0, "", message)), List.of(), 0);
    }
}
