package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

/**
 * A model in a service's model storage.
 *
 * @param name the name the service type knows the model by, as given to install and remove
 * @param sizeBytes the model's own size on disk, shared files included as the service type counts them
 * @param complete {@code false} while the model's download is interrupted or still running
 */
public record InstalledModel(String name, long sizeBytes, boolean complete) {

    public InstalledModel {
        Objects.requireNonNull(name, "name");
        if (name.isBlank() || sizeBytes < 0) {
            throw new IllegalArgumentException("Invalid installed model " + name + " of " + sizeBytes + " bytes");
        }
    }
}
