package com.careerpilot.network;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.network.dto.ReferralRequest;
import com.careerpilot.network.dto.ReferralResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReferralService {

    private final ReferralRepository referralRepository;
    private final ContactRepository contactRepository;

    private final com.careerpilot.common.CurrentUser currentUser;

    public ReferralService(ReferralRepository referralRepository, ContactRepository contactRepository,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.referralRepository = referralRepository;
        this.contactRepository = contactRepository;
    }

    @Transactional(readOnly = true)
    public List<ReferralResponse> list(Long contactId) {
        return referralRepository.findByContactIdOrderByCreatedAtDesc(requireContact(contactId).getId()).stream()
                .map(ReferralResponse::from)
                .toList();
    }

    @Transactional
    public ReferralResponse create(Long contactId, ReferralRequest request) {
        Contact contact = requireContact(contactId);
        Referral referral = new Referral();
        referral.setContact(contact);
        apply(referral, request);
        return ReferralResponse.from(referralRepository.save(referral));
    }

    @Transactional
    public ReferralResponse update(Long contactId, Long id, ReferralRequest request) {
        Referral referral = findOwned(contactId, id);
        apply(referral, request);
        return ReferralResponse.from(referral);
    }

    @Transactional
    public void delete(Long contactId, Long id) {
        referralRepository.delete(findOwned(contactId, id));
    }

    private Contact requireContact(Long contactId) {
        return contactRepository.findByIdAndOwnerId(contactId, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found: " + contactId));
    }

    private Referral findOwned(Long contactId, Long id) {
        requireContact(contactId);
        return referralRepository
                .findById(id)
                .filter(referral -> referral.getContact().getId().equals(contactId))
                .orElseThrow(() -> new ResourceNotFoundException("Referral not found: " + id));
    }

    private void apply(Referral referral, ReferralRequest request) {
        referral.setStatus(request.status());
        referral.setReferralDate(request.referralDate());
        referral.setNotes(request.notes());
    }
}
