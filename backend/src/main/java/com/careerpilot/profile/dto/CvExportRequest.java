package com.careerpilot.profile.dto;

import java.util.List;
import java.util.Set;

/**
 * Word CV dışa aktarma seçimi. {@code sections} null/boş ise tüm bölümler, {@code projectIds} null ise
 * tüm projeler dahil edilir (boş liste: hiç proje yok). Fotoğraf varsayılan olarak dahil EDİLMEZ.
 */
public record CvExportRequest(Set<Section> sections, List<Long> projectIds, Boolean includePhoto) {

    public enum Section { SUMMARY, EXPERIENCE, EDUCATION, SKILLS, PROJECTS, CERTIFICATIONS, LANGUAGES, LINKS }

    public static CvExportRequest all() {
        return new CvExportRequest(null, null, Boolean.FALSE);
    }

    public boolean wantsPhoto() {
        return Boolean.TRUE.equals(includePhoto);
    }

    public boolean includes(Section section) {
        return sections == null || sections.isEmpty() || sections.contains(section);
    }
}
