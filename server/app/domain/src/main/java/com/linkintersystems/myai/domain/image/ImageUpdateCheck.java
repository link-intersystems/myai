package com.linkintersystems.myai.domain.image;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record ImageUpdateCheck(LlmServiceId service, ImageRepository repository, Instant attemptedAt, List<RegistryTag> tags,
        Map<String, ImageDigest> digests, Optional<ImageUpdateFailure> failure) {

    public ImageUpdateCheck {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(attemptedAt, "attemptedAt");
        tags = List.copyOf(Objects.requireNonNull(tags, "tags"));
        digests = Map.copyOf(Objects.requireNonNull(digests, "digests"));
        Objects.requireNonNull(failure, "failure");
    }

    public ImageUpdateCheck(LlmServiceId service, ImageRepository repository, Instant attemptedAt, List<RegistryTag> tags,
            Map<String, ImageDigest> digests) {
        this(service, repository, attemptedAt, tags, digests, Optional.empty());
    }

    public ImageUpdateCheck failed(ImageUpdateFailure reason) {
        Objects.requireNonNull(reason, "reason");
        return new ImageUpdateCheck(service, repository, reason.at(), tags, digests, Optional.of(reason));
    }

    public boolean isDue(ImageRepository current, ImageUpdateSettings settings, Instant now) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(now, "now");
        if (failure.filter(reason -> reason.holdsBack(now)).isPresent()) {
            return false;
        }
        return !repository.equals(current) || intervalPassed(settings, now) || switchedOnSince(settings);
    }

    private boolean intervalPassed(ImageUpdateSettings settings, Instant now) {
        return !now.isBefore(attemptedAt.plus(settings.interval()));
    }

    private boolean switchedOnSince(ImageUpdateSettings settings) {
        return settings.switchedOnAt().filter(attemptedAt::isBefore).isPresent();
    }
}
