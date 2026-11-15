package com.linkintersystems.myai.port.in.image;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ImageVersionsView(String repository, Optional<String> currentTag, Optional<String> variant, boolean floating,
        boolean pickable, Instant checkedAt, Optional<String> error, Optional<Instant> retryAt, List<ImageTagView> tags) {

    public ImageVersionsView {
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(currentTag, "currentTag");
        Objects.requireNonNull(variant, "variant");
        Objects.requireNonNull(checkedAt, "checkedAt");
        Objects.requireNonNull(error, "error");
        Objects.requireNonNull(retryAt, "retryAt");
        tags = List.copyOf(Objects.requireNonNull(tags, "tags"));
    }
}
