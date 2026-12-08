package com.careerpilot.common;

/** Geçersiz dosya türü, boyutu veya bozuk/okunamayan içerik için (400 Bad Request). */
public class InvalidFileException extends RuntimeException {

    public InvalidFileException(String message) {
        super(message);
    }
}
