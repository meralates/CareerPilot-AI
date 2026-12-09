package com.careerpilot;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tüm entegrasyon testleri için ortak kurulum: tam Spring context + MockMvc + "test"
 * profili (ayrı, izole veritabanı — bkz. application-test.yml). Gerçek geliştirme
 * veritabanına veya kişisel veriye asla dokunulmaz.
 *
 * <p>{@code @Transactional}: her test metodu kendi transaction'ında çalışır ve metot
 * bitince otomatik rollback edilir — tek-kullanıcılı uygulamada (tek UserProfile satırı)
 * test metotları arasında veri sızıntısını önlemek için gereklidir.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(TestCurrentUserConfig.class)
@Transactional
public @interface IntegrationTest {
}
