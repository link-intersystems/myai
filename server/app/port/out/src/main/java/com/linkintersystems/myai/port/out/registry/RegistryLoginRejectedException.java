package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import java.util.Objects;

public final class RegistryLoginRejectedException extends ImageRegistryException {

    private final RegistryHost registry;

    public RegistryLoginRejectedException(RegistryHost registry) {
        super("The registry " + Objects.requireNonNull(registry, "registry") + " rejected the registry credential", null);
        this.registry = registry;
    }

    public RegistryHost registry() {
        return registry;
    }
}
