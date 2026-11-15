package com.linkintersystems.myai.adapter.registry;

import java.net.http.HttpResponse;
import java.util.Objects;
import java.util.Optional;

record RegistryAnswer(HttpResponse<String> response, Optional<String> token) {

    RegistryAnswer {
        Objects.requireNonNull(response, "response");
        Objects.requireNonNull(token, "token");
    }
}
