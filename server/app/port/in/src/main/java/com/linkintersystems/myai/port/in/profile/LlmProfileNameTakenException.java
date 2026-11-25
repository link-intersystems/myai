package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileName;

public class LlmProfileNameTakenException extends RuntimeException {

    public LlmProfileNameTakenException(LlmProfileName name) {
        super("Another profile is already named " + name);
    }
}
