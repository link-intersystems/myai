package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import java.util.Objects;

public final class ImagePullRejectedException extends ContainerRuntimeException {

    private final String image;
    private final RegistryHost registry;

    public ImagePullRejectedException(String image, RegistryHost registry, Throwable cause) {
        super("The registry " + Objects.requireNonNull(registry, "registry") + " refused to let "
                + Objects.requireNonNull(image, "image") + " be pulled", cause);
        this.image = image;
        this.registry = registry;
    }

    public String image() {
        return image;
    }

    public RegistryHost registry() {
        return registry;
    }
}
