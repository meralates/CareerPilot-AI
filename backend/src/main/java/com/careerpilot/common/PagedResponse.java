package com.careerpilot.common;

import java.util.List;
import org.springframework.data.domain.Page;

/** Spring Data {@link Page}'in dış API'ye sızdırılmayan, sade JSON temsili. */
public record PagedResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public static <T> PagedResponse<T> of(Page<T> page) {
        return new PagedResponse<>(
                page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
