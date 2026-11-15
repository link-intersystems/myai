package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredential;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

record BasicAuthorization(RegistryCredential credential) {

    BasicAuthorization {
        Objects.requireNonNull(credential, "credential");
    }

    String header() {
        String userAndSecret = credential.userName() + ":" + credential.secret().reveal();
        return "Basic " + Base64.getEncoder().encodeToString(userAndSecret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String toString() {
        return "Basic ****";
    }
}
