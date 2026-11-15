package com.linkintersystems.myai.plugins.generic;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.HttpResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

record ModelList(HttpResult result) {

    ModelList {
        Objects.requireNonNull(result, "result");
    }

    List<String> models() {
        if (!result.isSuccess()) {
            throw new IllegalStateException("The service answered " + result.status());
        }
        try {
            List<String> models = new ArrayList<>();
            new ObjectMapper().readTree(result.body()).path("data").forEach(model -> models.add(model.path("id").asText()));
            return models;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("The service sent no JSON model list", e);
        }
    }
}
