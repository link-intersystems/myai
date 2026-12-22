package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.HostMount;
import java.util.Objects;

final class ModelsStorage {

    static final String TARGET = "/root/.ollama/models";
    static final String PULLS = TARGET + "/myai-pulls";
    private static final String BLOBS = TARGET + "/blobs";
    private static final String BLOB_PREFIX = BLOBS + "/sha256-";

    private final OllamaSettings settings;

    ModelsStorage(OllamaSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    void mountInto(ContainerSpec.Builder spec) {
        settings.modelsPath().ifPresentOrElse(
                path -> spec.hostMount(new HostMount(path, TARGET, false)),
                () -> spec.volume(new ContainerVolume("models", TARGET, false)));
    }

    String blobsDirectory() {
        return BLOBS;
    }

    boolean isBlob(String path) {
        return path.startsWith(BLOB_PREFIX) && path.substring(BLOB_PREFIX.length()).matches("[0-9a-f]{64}");
    }
}
