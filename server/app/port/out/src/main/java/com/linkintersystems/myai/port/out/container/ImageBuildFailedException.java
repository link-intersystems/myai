package com.linkintersystems.myai.port.out.container;

import java.util.Objects;

public final class ImageBuildFailedException extends ContainerRuntimeException {

    private final String image;
    private final String reason;

    public ImageBuildFailedException(String image, String reason, Throwable cause) {
        super("Building " + Objects.requireNonNull(image, "image") + " failed: " + Objects.requireNonNull(reason, "reason"), cause);
        this.image = image;
        this.reason = reason;
    }

    public String image() {
        return image;
    }

    public String reason() {
        return reason;
    }
}
