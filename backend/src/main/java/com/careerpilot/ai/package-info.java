/**
 * Merkezi AI altyapısı: {@link com.careerpilot.ai.OpenRouterClient} (OpenRouter chat-completion
 * çağrısı, zaman aşımı + sınırlı tekrar deneme + hız sınırlama), {@code prompt} paketi
 * (versiyonlanabilir prompt şablonları + güvenilmeyen içerik sarmalayıcı) ve {@code schema}
 * paketi (AI çıktısı için JSON şema doğrulama). {@code analysis}, {@code roadmap} ve
 * {@code profile} (CV ayrıştırma, Sprint 3A) modülleri bu modüle bağımlıdır; {@code ai} hiçbir
 * zaman geri referans vermez. Model adı ortam değişkeninden okunur (bkz. application.yml,
 * {@code OPENROUTER_MODEL}) — Sprint 3A sonunda hâlâ boş olabilir, bu durumda
 * {@link com.careerpilot.ai.AiNotConfiguredException} fırlatılır ve uygulamanın diğer tüm
 * CRUD işlevleri etkilenmeden çalışmaya devam eder.
 */
package com.careerpilot.ai;
