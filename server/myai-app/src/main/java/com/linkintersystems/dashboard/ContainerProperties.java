package com.linkintersystems.dashboard;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * What a container's card offers: the models (Strata's {@code FAMILY} and {@code MODEL}), the number of GPUs in the
 * server ({@code gpus}, cards 0 to gpus - 1) and the roles one can give each of them (Strata's {@code GPU_ROLES}).
 */
@ConfigurationProperties("containers")
public record ContainerProperties(List<Model> models, Integer gpus, List<String> gpuRoles) {
    public ContainerProperties {
        models = models == null ? List.of() : List.copyOf(models);
        gpus = gpus == null ? 2 : gpus;
        gpuRoles = gpuRoles == null || gpuRoles.isEmpty() ? List.of("main", "helper") : List.copyOf(gpuRoles);
    }

    /** {@code family} and {@code model} as Strata names them, e.g. qwen and IQ3_S; {@code label} what the card shows. */
    public record Model(String family, String model, String label) {
        /** How the card and the API name it: family/model. */
        public String id() {
            return family + "/" + model;
        }
    }
}
