package com.careerpilot.insights.dto;

import java.time.LocalDate;
import java.util.List;

public record InsightsResponse(
        Metrics metrics,
        /** WEEK veya MONTH; veri aralığına göre backend seçer. */
        String granularity,
        List<TimeBucket> applicationsOverTime,
        List<CountItem> statusDistribution,
        List<CountItem> sources,
        List<CountItem> targetRoles,
        List<CountItem> seniority,
        List<FunnelStage> funnel,
        FilterOptions filterOptions,
        /** "Yeterli örnek" eşiği; altındaki (ama sıfırdan büyük) örneklerde "Small sample size" uyarısı gösterilir. */
        int minSampleSize) {

    public record Metrics(
            int totalApplications,
            int activeApplications,
            RateMetric responseRate,
            RateMetric interviewRate,
            int offerCount,
            int rejectionCount,
            AverageMetric averageResponseTime) {}

    /**
     * percentage payda &gt;= 1 iken gerçek orandır (pay/payda ile birlikte); payda 0 ise null.
     * smallSample = payda 1 veya 2 (oran gerçek ama küçük örnek uyarısı gerekir); sufficientData = payda &gt;= minSampleSize.
     */
    public record RateMetric(int numerator, int denominator, Double percentage, boolean smallSample, boolean sufficientData) {}

    /** days yalnızca sampleSize &gt;= 1 iken dolu; smallSample = 1 veya 2 örnek. */
    public record AverageMetric(Double days, int sampleSize, boolean smallSample, boolean sufficientData) {}

    public record TimeBucket(LocalDate start, int count) {}

    public record CountItem(String label, int count) {}

    public record FunnelStage(String stage, int count, Double percentOfApplied) {}

    public record FilterOptions(List<String> targetRoles) {}
}
