package com.linkintersystems.myai.port.in.image;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ImageTagView(String tag, String image, Optional<Instant> published, ImageTagKind kind, int rank, boolean current, boolean shownByDefault) {

    public ImageTagView {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(published, "published");
        Objects.requireNonNull(kind, "kind");
    }
}
