package com.careerpilot;

import java.util.Locale;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CareerPilotBackendApplication {

	// Arayüz dili İngilizce (bkz. CLAUDE.md) ama JVM'in varsayılan yerel ayarı çalıştırılan
	// makineye/konteynere göre değişebilir (ör. Türkçe) — bu, Spring'in yerleşik Bean Validation
	// mesajlarının (ör. @NotEmpty -> "boş değer olamaz") beklenmedik şekilde Türkçeleşmesine yol
	// açıyordu (bkz. docs/CHALLENGES.md). Bir static initializer kasıtlıdır: bu sınıf hem
	// main()'de hem de @SpringBootTest'in yapılandırma kaynağı olarak (paket üzerinden
	// @SpringBootConfiguration araması ile) her zaman yüklendiğinden, yalnızca main() içine
	// koymaktan farklı olarak JVM varsayılanını ApplicationContext başlamadan önce HEM gerçek
	// çalıştırmada HEM de testlerde tutarlı biçimde sabitler.
	static {
		Locale.setDefault(Locale.US);
	}

	public static void main(String[] args) {
		SpringApplication.run(CareerPilotBackendApplication.class, args);
	}

}
