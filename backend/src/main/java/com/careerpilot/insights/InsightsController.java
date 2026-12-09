package com.careerpilot.insights;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.insights.dto.InsightsFilter;
import com.careerpilot.insights.dto.InsightsResponse;
import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/insights")
public class InsightsController {

    private final ApplicationInsightsService insightsService;

    public InsightsController(ApplicationInsightsService insightsService) {
        this.insightsService = insightsService;
    }

    @GetMapping
    public InsightsResponse insights(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) ApplicationSource source,
            @RequestParam(required = false) String targetRole) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new BadRequestException("to must not be before from");
        }
        return insightsService.calculate(new InsightsFilter(from, to, status, source, targetRole));
    }
}
