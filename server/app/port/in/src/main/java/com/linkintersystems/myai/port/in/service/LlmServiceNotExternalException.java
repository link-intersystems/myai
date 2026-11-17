package com.linkintersystems.myai.port.in.service;

public class LlmServiceNotExternalException extends RuntimeException {

    public LlmServiceNotExternalException(String message) {
        super(message);
    }
}
