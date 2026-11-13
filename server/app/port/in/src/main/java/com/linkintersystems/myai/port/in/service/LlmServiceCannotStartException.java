package com.linkintersystems.myai.port.in.service;

public class LlmServiceCannotStartException extends RuntimeException {

    public LlmServiceCannotStartException(String message) {
        super(message);
    }
}
