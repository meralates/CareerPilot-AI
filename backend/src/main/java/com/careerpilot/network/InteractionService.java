package com.careerpilot.network;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.network.dto.InteractionRequest;
import com.careerpilot.network.dto.InteractionResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InteractionService {

    private final InteractionRepository interactionRepository;
    private final ContactRepository contactRepository;

    public InteractionService(InteractionRepository interactionRepository, ContactRepository contactRepository) {
        this.interactionRepository = interactionRepository;
        this.contactRepository = contactRepository;
    }

    @Transactional(readOnly = true)
    public List<InteractionResponse> list(Long contactId) {
        return interactionRepository.findByContactIdOrderByInteractionDateDesc(contactId).stream()
                .map(InteractionResponse::from)
                .toList();
    }

    @Transactional
    public InteractionResponse create(Long contactId, InteractionRequest request) {
        Contact contact = contactRepository
                .findById(contactId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found: " + contactId));
        Interaction interaction = new Interaction();
        interaction.setContact(contact);
        apply(interaction, request);
        return InteractionResponse.from(interactionRepository.save(interaction));
    }

    @Transactional
    public InteractionResponse update(Long contactId, Long id, InteractionRequest request) {
        Interaction interaction = findOwned(contactId, id);
        apply(interaction, request);
        return InteractionResponse.from(interaction);
    }

    @Transactional
    public void delete(Long contactId, Long id) {
        interactionRepository.delete(findOwned(contactId, id));
    }

    private Interaction findOwned(Long contactId, Long id) {
        return interactionRepository
                .findById(id)
                .filter(interaction -> interaction.getContact().getId().equals(contactId))
                .orElseThrow(() -> new ResourceNotFoundException("Interaction not found: " + id));
    }

    private void apply(Interaction interaction, InteractionRequest request) {
        interaction.setInteractionDate(request.interactionDate());
        interaction.setFollowUpDate(request.followUpDate());
        interaction.setNotes(request.notes());
    }
}
