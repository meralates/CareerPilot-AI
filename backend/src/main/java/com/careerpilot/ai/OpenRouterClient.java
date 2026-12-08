package com.careerpilot.ai;

import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;

/**
 * OpenRouter chat-completion çağrılarının tek giriş noktası. Üst modüller (ör. {@code profile})
 * yalnızca bu arayüze bağımlı olmalı — {@link OpenRouterClientImpl} testlerde
 * {@code @MockitoBean} ile kolayca değiştirilebilsin diye arayüz olarak tanımlanmıştır.
 */
public interface OpenRouterClient {

    AiCompletionResult complete(AiCompletionRequest request);
}
