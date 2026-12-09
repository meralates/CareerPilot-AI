package com.careerpilot.common;

/** Çakışan kaynak (ör. zaten kayıtlı e-posta) → HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
