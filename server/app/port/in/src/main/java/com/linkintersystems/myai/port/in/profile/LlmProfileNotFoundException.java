package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;

public class LlmProfileNotFoundException extends RuntimeException {

    public LlmProfileNotFoundException(LlmProfileId id) {
        super("There is no LLM profile " + id);
    }
}
