package com.careerpilot;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;

/**
 * {@link IntegrationTest}'in KASITLI olarak {@code @Transactional} OLMAYAN hâli (Sprint 3E).
 *
 * <p>{@code @IntegrationTest}'in sınıf seviyesindeki {@code @Transactional}'ı, test metodu
 * boyunca TEK bir fiziksel transaction/Hibernate oturumu paylaşılmasına yol açar — bu da gerçek
 * üretim trafiğinde (her HTTP isteği kendi taze transaction'ını/oturumunu açar) asla oluşmayacak
 * bir koşuldur ve Sprint 3D'de bulunan üç hatanın HİÇBİRİNİN 109 otomatik testten hiçbiri
 * tarafından yakalanamamasının kök nedenidir:
 * <ul>
 *   <li>bir iç çağrının {@code readOnly=true} sarmalayıcısı içinde yaptığı yazmanın sessizce
 *       engellenmesi (bkz. docs/CHALLENGES.md #25),</li>
 *   <li>bir iç çağrıda yakalanan istisnanın paylaşılan transaction'ı rollback-only işaretlemesi
 *       (bkz. docs/CHALLENGES.md #26),</li>
 *   <li>bir entity {@code Set}'inin oturumlar arası tutarsız yinelenme sırası (bkz.
 *       docs/CHALLENGES.md #27).</li>
 * </ul>
 *
 * <p>Bu meta-anotasyonu kullanan testler bu üç hata sınıfını da yakalayabilir, çünkü her MockMvc
 * HTTP çağrısı gerçek bir üretim isteği gibi kendi taze transaction'ını/oturumunu açar.
 *
 * <p><b>Önemli:</b> rollback YOKTUR — her test metodunun değişiklikleri kalıcı olarak commit
 * edilir. Bu anotasyonu kullanan her test sınıfı, oluşturduğu veriyi {@code @AfterEach} içinde
 * elle (repository üzerinden) temizlemelidir; aksi halde paylaşılan {@code careerpilot_test}
 * veritabanında kalıcı artık veri bırakır ve diğer (rollback'e dayanan) testlerin varsaydığı
 * "temiz" başlangıç durumunu bozabilir.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(TestCurrentUserConfig.class)
public @interface NonTransactionalIntegrationTest {
}
