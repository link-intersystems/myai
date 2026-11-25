package com.linkintersystems.myai.port.in.profile;

public class LlmProfilesSwitchedOffException extends RuntimeException {

    public LlmProfilesSwitchedOffException() {
        super("Profiles are switched off");
    }
}
