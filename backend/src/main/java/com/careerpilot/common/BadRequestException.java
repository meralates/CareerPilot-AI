package com.careerpilot.common;

/** Bean Validation ile ifade edilemeyen çapraz alan kuralları için (400 Bad Request). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
