package com.careerpilot.roadmap.dto;

import java.util.List;

/** {@code jobPostingIds} opsiyoneldir — roadmap üretmek için toplu ilan analizi zorunlu değildir (FR-07). */
public record RoadmapGenerateRequest(List<Long> jobPostingIds) {

    public List<Long> jobPostingIdsOrEmpty() {
        return jobPostingIds == null ? List.of() : jobPostingIds;
    }
}
