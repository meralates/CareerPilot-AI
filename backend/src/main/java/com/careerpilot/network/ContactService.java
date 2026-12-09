package com.careerpilot.network;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.network.dto.ContactRequest;
import com.careerpilot.network.dto.ContactResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {

    private final ContactRepository contactRepository;
    private final CategoryRepository categoryRepository;
    private final InteractionRepository interactionRepository;
    private final ReferralRepository referralRepository;
    private final com.careerpilot.common.CurrentUser currentUser;

    public ContactService(
            ContactRepository contactRepository,
            CategoryRepository categoryRepository,
            InteractionRepository interactionRepository,
            ReferralRepository referralRepository,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.contactRepository = contactRepository;
        this.categoryRepository = categoryRepository;
        this.interactionRepository = interactionRepository;
        this.referralRepository = referralRepository;
    }

    @Transactional(readOnly = true)
    public List<ContactResponse> search(String search, Long categoryId) {
        List<Contact> contacts = categoryId != null
                ? contactRepository.findByCategoryId(currentUser.id(), categoryId)
                : contactRepository.search(currentUser.id(), blankToNull(search));
        if (categoryId != null && search != null && !search.isBlank()) {
            String needle = search.toLowerCase();
            contacts = contacts.stream()
                    .filter(contact -> contact.getFullName().toLowerCase().contains(needle)
                            || (contact.getCompany() != null && contact.getCompany().toLowerCase().contains(needle)))
                    .toList();
        }
        return contacts.stream().map(ContactResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ContactResponse get(Long id) {
        return ContactResponse.from(findOrThrow(id));
    }

    @Transactional
    public ContactResponse create(ContactRequest request) {
        Contact contact = new Contact();
        contact.setOwnerId(currentUser.id());
        apply(contact, request);
        return ContactResponse.from(contactRepository.save(contact));
    }

    @Transactional
    public ContactResponse update(Long id, ContactRequest request) {
        Contact contact = findOrThrow(id);
        apply(contact, request);
        return ContactResponse.from(contact);
    }

    @Transactional
    public void delete(Long id) {
        Contact contact = findOrThrow(id);
        interactionRepository.deleteByContactId(contact.getId());
        referralRepository.deleteByContactId(contact.getId());
        contactRepository.delete(contact);
    }

    private Contact findOrThrow(Long id) {
        return contactRepository.findByIdAndOwnerId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found: " + id));
    }

    private void apply(Contact contact, ContactRequest request) {
        contact.setFullName(request.fullName());
        contact.setCompany(request.company());
        contact.setTitle(request.title());
        contact.setUniversity(request.university());
        contact.setGraduationYear(request.graduationYear());
        contact.setLinkedinUrl(request.linkedinUrl());
        contact.setEmail(request.email());
        contact.setPhone(request.phone());
        contact.setContactStatus(request.contactStatus());
        contact.setReferralStatus(request.referralStatus());
        contact.setNotes(request.notes());

        Set<Category> categories = new HashSet<>();
        if (request.categoryIds() != null && !request.categoryIds().isEmpty()) {
            categories.addAll(categoryRepository.findByIdInAndOwnerId(request.categoryIds(), currentUser.id()));
            if (categories.size() != new HashSet<>(request.categoryIds()).size()) {
                throw new com.careerpilot.common.BadRequestException("One or more categories were not found");
            }
        }
        contact.setCategories(categories);
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
