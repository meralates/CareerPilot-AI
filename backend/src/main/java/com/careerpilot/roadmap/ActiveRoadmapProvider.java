package com.careerpilot.roadmap;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.profile.UserProfile;
import com.careerpilot.profile.UserProfileRepository;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Aktif roadmap" = kullanıcının yaşam döngüsü ACTIVE olan en son roadmap'i (Sprint 6: geçmiş/tamamlanan planlar hariç). Salt okunurdur: profil yoksa
 * oluşturmaz (Sprint 3D'deki readOnly içinde yazma hatasını tekrarlamamak için
 * {@code ProfileService.getOrCreateProfile()} burada KULLANILMAZ).
 */
@Component
public class ActiveRoadmapProvider {

    private final UserProfileRepository userProfileRepository;
    private final RoadmapRepository roadmapRepository;
    private final com.careerpilot.common.CurrentUser currentUser;

    public ActiveRoadmapProvider(UserProfileRepository userProfileRepository, RoadmapRepository roadmapRepository,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.userProfileRepository = userProfileRepository;
        this.roadmapRepository = roadmapRepository;
    }

    @Transactional(readOnly = true)
    public Optional<Roadmap> find() {
        return userProfileRepository.findByUserId(currentUser.id())
                .map(UserProfile::getId)
                .flatMap(id -> roadmapRepository.findFirstByUserProfileIdAndStatusAndLifecycleOrderByCreatedAtDesc(
                        id, AnalysisStatus.SUCCESS, RoadmapLifecycle.ACTIVE));
    }
}
