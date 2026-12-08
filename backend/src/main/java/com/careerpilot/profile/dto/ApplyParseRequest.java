package com.careerpilot.profile.dto;

import jakarta.validation.Valid;
import java.util.List;

/**
 * Yalnızca kullanıcının onayladığı/düzenlediği öğeler buraya dahil edilir — frontend, AI
 * önerilerinin tamamını değil, kullanıcının işaretlediği alt kümeyi gönderir. {@code workExperience}
 * hem "Work Experience" hem "Internships" bölümlerini kapsar ({@code employmentType} ile ayrılır).
 * Her liste boş/eksik olabilir; var olan profil kayıtları bu işlemden hiçbir zaman etkilenmez
 * (yalnızca yeni kayıt oluşturulur, güncelleme/silme yapılmaz).
 */
public record ApplyParseRequest(
        @Valid List<EducationRequest> education,
        @Valid List<WorkExperienceRequest> workExperience,
        @Valid List<CertificateRequest> certificates,
        @Valid List<SkillRequest> skills,
        @Valid List<ProjectRequest> projects,
        @Valid List<LanguageRequest> languages) {
}
