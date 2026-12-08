package com.careerpilot.network.dto;

import com.careerpilot.network.Contact;
import com.careerpilot.network.ContactStatus;
import com.careerpilot.network.ReferralStatus;
import java.util.List;

public record ContactResponse(
        Long id,
        String fullName,
        String company,
        String title,
        String university,
        Integer graduationYear,
        String linkedinUrl,
        String email,
        String phone,
        ContactStatus contactStatus,
        ReferralStatus referralStatus,
        String notes,
        List<CategoryResponse> categories) {

    public static ContactResponse from(Contact contact) {
        List<CategoryResponse> categories = contact.getCategories().stream()
                .map(CategoryResponse::from)
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
        return new ContactResponse(
                contact.getId(),
                contact.getFullName(),
                contact.getCompany(),
                contact.getTitle(),
                contact.getUniversity(),
                contact.getGraduationYear(),
                contact.getLinkedinUrl(),
                contact.getEmail(),
                contact.getPhone(),
                contact.getContactStatus(),
                contact.getReferralStatus(),
                contact.getNotes(),
                categories);
    }
}
