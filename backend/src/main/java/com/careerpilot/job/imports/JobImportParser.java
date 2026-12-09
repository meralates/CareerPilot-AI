package com.careerpilot.job.imports;

import com.careerpilot.common.BadRequestException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/** JSON (dizi veya {"jobs": [...]}) ve CSV (virgül/noktalı virgül, tırnaklı alanlar) içeriğini ham satırlara çevirir. */
@Component
class JobImportParser {

    static final int MAX_ROWS = 200;
    static final int MAX_CONTENT_CHARS = 1_500_000;

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("title", "position"), Map.entry("jobtitle", "position"), Map.entry("role", "position"),
            Map.entry("description", "fulltext"), Map.entry("jobdescription", "fulltext"), Map.entry("text", "fulltext"),
            Map.entry("workmodel", "workmode"), Map.entry("remote", "workmode"),
            Map.entry("employment", "employmenttype"), Map.entry("type", "employmenttype"),
            Map.entry("link", "url"), Map.entry("joburl", "url"),
            Map.entry("experience", "experiencerequirements"), Map.entry("technologies", "technicalrequirements"),
            Map.entry("skills", "technicalrequirements"), Map.entry("technicalskills", "technicalrequirements"));

    private final ObjectMapper objectMapper;

    JobImportParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    List<ImportRow> parse(String format, String content) {
        if (content == null || content.isBlank()) {
            throw new BadRequestException("The import file is empty.");
        }
        if (content.length() > MAX_CONTENT_CHARS) {
            throw new BadRequestException("The import file is too large (max ~1.5 MB).");
        }
        List<ImportRow> rows = switch (format == null ? "" : format.toUpperCase(Locale.ROOT)) {
            case "JSON" -> parseJson(content);
            case "CSV" -> parseCsv(content);
            default -> throw new BadRequestException("format must be JSON or CSV.");
        };
        if (rows.isEmpty()) {
            throw new BadRequestException("The import file contains no job rows.");
        }
        if (rows.size() > MAX_ROWS) {
            throw new BadRequestException("Too many rows: at most " + MAX_ROWS + " jobs per import (found " + rows.size() + ").");
        }
        return rows;
    }

    private List<ImportRow> parseJson(String content) {
        JsonNode root;
        try {
            root = objectMapper.readTree(content);
        } catch (Exception ex) {
            throw new BadRequestException("The file is not valid JSON.");
        }
        JsonNode array = root != null && root.isObject() && root.has("jobs") ? root.get("jobs") : root;
        if (array == null || !array.isArray()) {
            throw new BadRequestException("JSON must be an array of jobs (or an object with a \"jobs\" array).");
        }
        List<ImportRow> rows = new ArrayList<>();
        int n = 0;
        for (JsonNode node : array) {
            n++;
            Map<String, String> fields = new LinkedHashMap<>();
            if (node.isObject()) {
                node.fields().forEachRemaining(e -> fields.put(canonical(e.getKey()), asText(e.getValue())));
            }
            rows.add(new ImportRow(n, fields));
        }
        return rows;
    }

    private String asText(JsonNode value) {
        if (value == null || value.isNull()) {
            return "";
        }
        if (value.isArray()) {
            List<String> parts = new ArrayList<>();
            value.forEach(v -> parts.add(v.asText()));
            return String.join(";", parts);
        }
        return value.asText();
    }

    private List<ImportRow> parseCsv(String content) {
        String text = content.startsWith("﻿") ? content.substring(1) : content;
        List<List<String>> records = readCsvRecords(text, detectDelimiter(text));
        if (records.size() < 2) {
            throw new BadRequestException("CSV needs a header row and at least one job row.");
        }
        List<String> header = records.get(0).stream().map(this::canonical).toList();
        List<ImportRow> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            List<String> record = records.get(i);
            Map<String, String> fields = new LinkedHashMap<>();
            for (int c = 0; c < header.size(); c++) {
                fields.put(header.get(c), c < record.size() ? record.get(c).trim() : "");
            }
            rows.add(new ImportRow(i, fields));
        }
        return rows;
    }

    private char detectDelimiter(String text) {
        String firstLine = text.lines().findFirst().orElse("");
        return firstLine.chars().filter(ch -> ch == ';').count() > firstLine.chars().filter(ch -> ch == ',').count() ? ';' : ',';
    }

    private List<List<String>> readCsvRecords(String text, char delimiter) {
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == delimiter) {
                current.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                current.add(field.toString());
                field.setLength(0);
                if (current.stream().anyMatch(v -> !v.isBlank())) {
                    records.add(current);
                }
                current = new ArrayList<>();
            } else {
                field.append(ch);
            }
        }
        if (quoted) {
            throw new BadRequestException("CSV has an unterminated quoted field.");
        }
        current.add(field.toString());
        if (current.stream().anyMatch(v -> !v.isBlank())) {
            records.add(current);
        }
        return records;
    }

    private String canonical(String name) {
        String key = name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return ALIASES.getOrDefault(key, key);
    }
}
