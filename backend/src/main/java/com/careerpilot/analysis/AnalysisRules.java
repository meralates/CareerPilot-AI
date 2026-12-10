package com.careerpilot.analysis;

/**
 * Deterministik analiz kurallarının sürümü (kanıt koruması, ilan bağlamı filtresi, puanlama, çıktı doğrulaması).
 * Prompt sürümünden AYRIDIR: backend kuralı değiştiğinde de eski sonuç yeni bir analiz talebine önbellekten dönmemeli.
 * Bu kurallardan biri davranış değiştirirse değeri artırın; eski analiz satırları silinmez.
 */
public final class AnalysisRules {

    public static final String VERSION = "r4";

    private AnalysisRules() {
    }
}
