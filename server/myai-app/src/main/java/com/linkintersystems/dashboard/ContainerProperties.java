package com.linkintersystems.dashboard;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** The models a container's card offers (Strata's {@code FAMILY} and {@code MODEL}). */
@ConfigurationProperties("containers")
public record ContainerProperties(List<Model> models) {
    public ContainerProperties {
        models = models == null ? List.of() : List.copyOf(models);
    }

    /** {@code family} and {@code model} as Strata names them, e.g. qwen and IQ3_S; {@code label} what the card shows. */
    public record Model(String family, String model, String label) {
        /** How the card and the API name it: family/model. */
        public String id() {
            return family + "/" + model;
        }
    }
}
