package com.linkintersystems.myai.plugin.api;

import java.util.Set;

public interface ReferencedServices {

    Set<String> referencedServices(Settings settings);

    default Set<ModelReference> referencedModels(Settings settings) {
        return Set.of();
    }
}
