package com.careerpilot.common;

/** Yeni kullanıcı oluşturulduğunda yayınlanır; modüller kendi başlangıç verilerini kurar (ör. varsayılan kategoriler). */
public record UserRegisteredEvent(Long userId) {
}
