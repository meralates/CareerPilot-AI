package com.careerpilot.common;

/** Harici (AI dışı) bir veri kaynağına ulaşılamadı → 502. */
public class UpstreamUnavailableException extends RuntimeException {

    public UpstreamUnavailableException(String message) {
        super(message);
    }
}
