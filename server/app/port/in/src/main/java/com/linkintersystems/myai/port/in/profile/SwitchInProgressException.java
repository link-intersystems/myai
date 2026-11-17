package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileName;

public class SwitchInProgressException extends RuntimeException {

    public SwitchInProgressException(LlmProfileName profile) {
        super("A switch to the LLM profile " + profile + " is in progress");
    }
}
