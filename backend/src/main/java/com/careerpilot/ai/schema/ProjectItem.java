package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectItem(String name, String description, String techStack) {
}
