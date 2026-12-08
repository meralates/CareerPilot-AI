package com.careerpilot.profile;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.CertificateRequest;
import com.careerpilot.profile.dto.CertificateResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CertificateService {

    private final CertificateRepository certificateRepository;
    private final ProfileService profileService;

    public CertificateService(CertificateRepository certificateRepository, ProfileService profileService) {
        this.certificateRepository = certificateRepository;
        this.profileService = profileService;
    }

    @Transactional
    public List<CertificateResponse> list() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return certificateRepository.findByUserProfileIdOrderByIssueDateDesc(profileId).stream()
                .map(CertificateResponse::from)
                .toList();
    }

    @Transactional
    public CertificateResponse create(CertificateRequest request) {
        Certificate certificate = new Certificate();
        certificate.setUserProfile(profileService.getOrCreateProfile());
        apply(certificate, request);
        return CertificateResponse.from(certificateRepository.save(certificate));
    }

    @Transactional
    public CertificateResponse update(Long id, CertificateRequest request) {
        Certificate certificate = findOwned(id);
        apply(certificate, request);
        return CertificateResponse.from(certificate);
    }

    @Transactional
    public void delete(Long id) {
        certificateRepository.delete(findOwned(id));
    }

    private Certificate findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return certificateRepository
                .findById(id)
                .filter(certificate -> certificate.getUserProfile().getId().equals(profileId))
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found: " + id));
    }

    private void apply(Certificate certificate, CertificateRequest request) {
        certificate.setName(request.name());
        certificate.setIssuingOrganization(request.issuingOrganization());
        certificate.setIssueDate(request.issueDate());
        certificate.setExpiryDate(request.expiryDate());
        certificate.setCredentialUrl(request.credentialUrl());
    }
}
