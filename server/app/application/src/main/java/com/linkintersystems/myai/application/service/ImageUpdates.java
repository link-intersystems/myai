package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.plugin.api.ImageTag;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPort;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class ImageUpdates {

    private final ImageUpdateCheckRepositoryPort checks;
    private final ImageUpdateSettingsRepositoryPort settings;
    private final ContainerRuntimePort runtime;

    public ImageUpdates(ImageUpdateCheckRepositoryPort checks, ImageUpdateSettingsRepositoryPort settings, ContainerRuntimePort runtime) {
        this.checks = Objects.requireNonNull(checks, "checks");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    boolean offersVersions(ProvidedLlmServiceType type) {
        return type.type() instanceof ManagedLlmServiceType && settings.load().enabled();
    }

    boolean isUpdateable(ServiceImage image, Optional<ManagedContainer> container) {
        Optional<ImageUpdateCheck> check = checks.find(image.service().id()).filter(found -> found.repository().equals(image.repository()));
        if (!settings.load().enabled() || check.isEmpty() || !(image.type() instanceof ImageVersioning versioning)) {
            return false;
        }
        Optional<String> tag = image.image().tag();
        return tag.flatMap(versioning::imageTag).map(current -> switch (current) {
            case ImageTag.Versioned versioned -> hasNewerVersion(versioned, check.get(), versioning);
            case ImageTag.Floating floating -> movedOn(floating, check.get(), container);
        }).orElse(false);
    }

    private boolean hasNewerVersion(ImageTag.Versioned current, ImageUpdateCheck check, ImageVersioning versioning) {
        return check.tags().stream().flatMap(tag -> versioning.imageTag(tag.name()).stream())
                .filter(ImageTag.Versioned.class::isInstance).map(ImageTag.Versioned.class::cast)
                .anyMatch(candidate -> candidate.variant().equals(current.variant()) && candidate.version().compareTo(current.version()) > 0);
    }

    private boolean movedOn(ImageTag.Floating current, ImageUpdateCheck check, Optional<ManagedContainer> container) {
        Optional<ImageDigest> registryDigest = Optional.ofNullable(check.digests().get(current.name()));
        if (registryDigest.isEmpty() || container.isEmpty()) {
            return false;
        }
        Set<ImageDigest> running = runtime.registryDigests(container.get());
        return !running.isEmpty() && !running.contains(registryDigest.get());
    }
}
