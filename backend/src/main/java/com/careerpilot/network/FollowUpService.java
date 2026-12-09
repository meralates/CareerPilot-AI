package com.careerpilot.network;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Network takip tarihlerinin TEK kural kaynağı (Career Calendar ve Dashboard birlikte kullanır).
 *
 * <p>Bir takip, aynı kişiyle takip tarihinde veya sonrasında BAŞKA bir görüşme kaydedildiyse
 * "tamamlanmış" sayılır. Tamamlanmamış takipler "pending"dir; INACTIVE kişilerin takipleri
 * hatırlatılmaz. Tüm hesap salt okunurdur.
 */
@Service
public class FollowUpService {

    public record FollowUp(
            Long interactionId,
            Long contactId,
            String contactName,
            String company,
            LocalDate followUpDate,
            boolean completed,
            boolean contactInactive) {}

    private final InteractionRepository interactionRepository;

    private final com.careerpilot.common.CurrentUser currentUser;

    public FollowUpService(InteractionRepository interactionRepository, com.careerpilot.common.CurrentUser currentUser) {
        this.interactionRepository = interactionRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<FollowUp> between(LocalDate from, LocalDate to) {
        return toFollowUps(interactionRepository.findFollowUpsBetween(currentUser.id(), from, to));
    }

    /** Henüz tamamlanmamış takipler; kişi başına en erken tarihli olan, tarihe göre artan. */
    @Transactional(readOnly = true)
    public List<FollowUp> pending() {
        Map<Long, FollowUp> earliestPerContact = new LinkedHashMap<>();
        for (FollowUp followUp : toFollowUps(interactionRepository.findAllWithFollowUp(currentUser.id()))) {
            if (!followUp.completed() && !followUp.contactInactive()) {
                earliestPerContact.putIfAbsent(followUp.contactId(), followUp);
            }
        }
        return earliestPerContact.values().stream()
                .sorted(Comparator.comparing(FollowUp::followUpDate).thenComparing(FollowUp::interactionId))
                .toList();
    }

    private List<FollowUp> toFollowUps(List<Interaction> withFollowUp) {
        if (withFollowUp.isEmpty()) {
            return List.of();
        }
        Collection<Long> contactIds =
                withFollowUp.stream().map(i -> i.getContact().getId()).distinct().toList();
        Map<Long, List<Interaction>> interactionsByContact = interactionRepository.findByContactIdIn(contactIds).stream()
                .collect(Collectors.groupingBy(i -> i.getContact().getId()));
        return withFollowUp.stream()
                .map(i -> {
                    Contact contact = i.getContact();
                    boolean completed = interactionsByContact.getOrDefault(contact.getId(), List.of()).stream()
                            .anyMatch(other -> !other.getId().equals(i.getId())
                                    && !other.getInteractionDate().isBefore(i.getFollowUpDate()));
                    return new FollowUp(
                            i.getId(),
                            contact.getId(),
                            contact.getFullName(),
                            contact.getCompany(),
                            i.getFollowUpDate(),
                            completed,
                            contact.getContactStatus() == ContactStatus.INACTIVE);
                })
                .toList();
    }
}
