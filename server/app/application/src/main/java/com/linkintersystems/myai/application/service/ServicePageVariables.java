package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Map;
import java.util.Objects;

final class ServicePageVariables {

    static final String INSTALLED_MODELS = "installedModels";

    private final InstalledModelNames installedModels;

    ServicePageVariables(InstalledModelNames installedModels) {
        this.installedModels = Objects.requireNonNull(installedModels, "installedModels");
    }

    Map<String, Object> of(LlmServiceId service) {
        return Map.of(INSTALLED_MODELS, installedModels.installedModels(service));
    }
}
