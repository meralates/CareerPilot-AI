package com.careerpilot.job.fetch;

/** Bir ilan sayfasının metnini güvenli biçimde alır. Başarısızlık {@link JobPageUnreadableException} ile bildirilir. */
public interface JobPageFetcher {

    /** @return sayfanın düz metin hâli (HTML etiketleri ayıklanmış); asla boş/tahmini içerik dönmez. */
    FetchedPage fetch(String url);

    record FetchedPage(String finalUrl, String text) {
    }
}
