package com.careerpilot.analysis;

import java.util.Locale;

/**
 * Bulk Job Analysis'te (FR-06) "aynı teknoloji bir ilanda yalnızca bir kez sayılsın" kuralı için
 * deterministik bir normalleştirme anahtarı üretir: baş/son boşluk kırpılır, küçük harfe
 * çevrilir, iç boşluklar tek boşluğa indirgenir. Bu, farklı ilanlardaki en yaygın yazım
 * farkını (büyük/küçük harf, fazladan boşluk — ör. "Spring Boot" / "spring  boot" / "SPRING BOOT")
 * kapsar.
 *
 * <p><b>Kasıtlı olarak yapılmayan:</b> eş anlamlı/varyant birleştirme (ör. "Postgres" ≈
 * "PostgreSQL", "Node.js" ≈ "NodeJS") — bu, gelişigüzel bir eş anlamlılar sözlüğü gerektirir ve
 * "deterministik normalize et" talebinin ötesine, öznel bir NLP eşleştirmesine geçer. Bilinen bir
 * sınır olarak kayda geçirilmiştir (bkz. docs/sprint-reports/sprint-03d.md).
 */
public final class TechnologyNormalizer {

    private TechnologyNormalizer() {
    }

    /** Gruplama/karşılaştırma anahtarı — görüntüleme için kullanılmaz.
     *
     * <p>{@code Locale.ROOT} kasıtlıdır: varsayılan (platform) yerel ayarla {@code toLowerCase()}
     * çağrısı Türkçe gibi "dotted/dotless i" kuralı olan yerel ayarlarda "SPRING"'i "sprıng"'e
     * çevirir — aynı teknoloji adı farklı sunucu/işletim sistemi yerel ayarlarında FARKLI
     * normalleştirilmiş anahtarlar üretirdi, ki bu tam olarak "deterministik" talebinin tersidir. */
    public static String normalize(String rawName) {
        if (rawName == null) {
            return "";
        }
        return rawName.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
