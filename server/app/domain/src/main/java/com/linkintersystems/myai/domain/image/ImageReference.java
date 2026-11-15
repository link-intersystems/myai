package com.linkintersystems.myai.domain.image;

import java.util.Objects;
import java.util.Optional;

public record ImageReference(String value) {

    private static final String DEFAULT_TAG = "latest";
    private static final String OFFICIAL_IMAGES = "library/";
    private static final String LEGACY_DOCKER_HUB = "index.docker.io";

    public ImageReference {
        Objects.requireNonNull(value, "value");
        if (value.isBlank() || value.strip().length() != value.length()) {
            throw new IllegalArgumentException("Invalid image reference: '" + value + "'");
        }
    }

    public ImageRepository repository() {
        String name = name();
        int firstSlash = name.indexOf('/');
        if (firstSlash < 0 || !isRegistry(name.substring(0, firstSlash))) {
            return dockerHub(name);
        }
        String registry = name.substring(0, firstSlash);
        String path = name.substring(firstSlash + 1);
        return isDockerHub(registry) ? dockerHub(path) : new ImageRepository(registry, path);
    }

    public Optional<String> tag() {
        String withoutDigest = withoutDigest();
        int tagSeparator = tagSeparator(withoutDigest);
        if (tagSeparator >= 0) {
            return Optional.of(withoutDigest.substring(tagSeparator + 1));
        }
        return isPinnedByDigest() ? Optional.empty() : Optional.of(DEFAULT_TAG);
    }

    public ImageReference withTag(String tag) {
        Objects.requireNonNull(tag, "tag");
        return new ImageReference(name() + ":" + tag);
    }

    private String name() {
        String withoutDigest = withoutDigest();
        int tagSeparator = tagSeparator(withoutDigest);
        return tagSeparator < 0 ? withoutDigest : withoutDigest.substring(0, tagSeparator);
    }

    private String withoutDigest() {
        int digestSeparator = value.indexOf('@');
        return digestSeparator < 0 ? value : value.substring(0, digestSeparator);
    }

    private boolean isPinnedByDigest() {
        return value.indexOf('@') >= 0;
    }

    private int tagSeparator(String reference) {
        int lastColon = reference.lastIndexOf(':');
        return lastColon > reference.lastIndexOf('/') ? lastColon : -1;
    }

    private boolean isRegistry(String firstSegment) {
        return firstSegment.contains(".") || firstSegment.contains(":") || firstSegment.equals("localhost");
    }

    private boolean isDockerHub(String registry) {
        return registry.equals(ImageRepository.DOCKER_HUB) || registry.equals(LEGACY_DOCKER_HUB);
    }

    private ImageRepository dockerHub(String path) {
        String hubPath = path.contains("/") ? path : OFFICIAL_IMAGES + path;
        return new ImageRepository(ImageRepository.DOCKER_HUB, hubPath);
    }
}
