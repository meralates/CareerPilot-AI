package com.careerpilot.insights;

import com.careerpilot.insights.dto.InsightsFilter;
import com.careerpilot.insights.dto.InsightsResponse;
import com.careerpilot.job.Application;
import com.careerpilot.job.ApplicationRepository;
import com.careerpilot.job.StatusEvent;
import com.careerpilot.job.StatusEventRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** İki sorgu (başvurular+ilanlar, durum geçmişleri) → saf {@link InsightsCalculator}. Yazma yok. */
@Service
public class ApplicationInsightsService {

    private final ApplicationRepository applicationRepository;
    private final StatusEventRepository statusEventRepository;
    private final Clock clock;
    private final com.careerpilot.common.CurrentUser currentUser;

    public ApplicationInsightsService(
            ApplicationRepository applicationRepository, StatusEventRepository statusEventRepository, Clock clock,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.applicationRepository = applicationRepository;
        this.statusEventRepository = statusEventRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public InsightsResponse calculate(InsightsFilter filter) {
        List<Application> applications = applicationRepository.findAllSubmitted(currentUser.id());
        Map<Long, List<StatusEvent>> eventsByApplication = applications.isEmpty()
                ? Map.of()
                : statusEventRepository
                        .findByApplicationIdIn(applications.stream().map(Application::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(e -> e.getApplication().getId()));
        List<ApplicationFacts> facts = applications.stream()
                .map(a -> ApplicationFacts.from(a, eventsByApplication.getOrDefault(a.getId(), List.of()), clock.getZone()))
                .toList();
        return InsightsCalculator.calculate(facts, filter, clock.getZone());
    }
}
