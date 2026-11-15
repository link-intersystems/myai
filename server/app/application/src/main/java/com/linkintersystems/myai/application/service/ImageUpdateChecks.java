package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.ImageUpdateFailure;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.registry.ImageRegistryException;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

final class ImageUpdateChecks {

    private final ImageRegistryPort registry;
    private final ImageUpdateCheckRepositoryPort checks;
    private final Clock clock;

    ImageUpdateChecks(ImageRegistryPort registry, ImageUpdateCheckRepositoryPort checks, Clock clock) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.checks = Objects.requireNonNull(checks, "checks");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    void run(List<ServiceImage> images) {
        Map<ImageRepository, List<ServiceImage>> byRepository = images.stream()
                .collect(Collectors.groupingBy(ServiceImage::repository, LinkedHashMap::new, Collectors.toList()));
        byRepository.forEach(this::check);
    }

    private void check(ImageRepository repository, List<ServiceImage> images) {
        Instant now = clock.instant();
        try {
            List<RegistryTag> tags = registry.tags(repository);
            Map<String, ImageDigest> digests = floatingDigests(repository, images);
            images.forEach(image -> checks.save(new ImageUpdateCheck(image.service().id(), repository, now, tags, digests)));
        } catch (ImageRegistryException e) {
            ImageUpdateFailure failure = new ImageUpdateFailures().of(e, now);
            images.forEach(image -> checks.save(lastCheckOf(image, repository).failed(failure)));
        }
    }

    private Map<String, ImageDigest> floatingDigests(ImageRepository repository, List<ServiceImage> images) {
        Map<String, ImageDigest> digests = new LinkedHashMap<>();
        images.stream().flatMap(image -> image.floatingTag().stream()).distinct()
                .forEach(tag -> digestOf(repository, tag).ifPresent(digest -> digests.put(tag, digest)));
        return digests;
    }

    private Optional<ImageDigest> digestOf(ImageRepository repository, String tag) {
        try {
            return Optional.of(registry.digest(repository, tag));
        } catch (ImageRegistryException e) {
            return Optional.empty();
        }
    }

    private ImageUpdateCheck lastCheckOf(ServiceImage image, ImageRepository repository) {
        Optional<ImageUpdateCheck> last = checks.find(image.service().id()).filter(check -> check.repository().equals(repository));
        return last.orElseGet(() -> new ImageUpdateCheck(image.service().id(), repository, clock.instant(), List.of(), Map.of()));
    }
}
