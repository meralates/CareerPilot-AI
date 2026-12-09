package com.careerpilot.network;

import com.careerpilot.common.CurrentUser;
import com.careerpilot.network.CompanyNameMatcher.Confidence;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bir şirket adını, YALNIZCA oturumdaki kullanıcının Network Hub kişileriyle deterministik olarak eşleştirir.
 * AI kullanılmaz; kişi iletişim bilgileri (e-posta, telefon, not) bu servisten dışarı çıkmaz.
 */
@Service
public class NetworkCompanyMatchService {

    public record Match(Long contactId, String fullName, String position, String company,
            List<String> categories, Confidence confidence) {
    }

    private final ContactRepository contactRepository;
    private final CurrentUser currentUser;

    public NetworkCompanyMatchService(ContactRepository contactRepository, CurrentUser currentUser) {
        this.contactRepository = contactRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<Match> findByCompany(String company) {
        if (CompanyNameMatcher.normalize(company).isEmpty()) {
            return List.of();
        }
        return contactRepository.search(currentUser.id(), null).stream()
                .map(c -> new Object[] {c, CompanyNameMatcher.compare(company, c.getCompany())})
                .filter(pair -> pair[1] != Confidence.NONE)
                .map(pair -> {
                    Contact c = (Contact) pair[0];
                    return new Match(c.getId(), c.getFullName(), c.getTitle(), c.getCompany(),
                            c.getCategories().stream().map(Category::getName).sorted().toList(), (Confidence) pair[1]);
                })
                .sorted(Comparator.comparing(Match::confidence).thenComparing(Match::fullName))
                .toList();
    }
}
