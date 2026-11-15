package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.image.ImageTagView;
import com.linkintersystems.myai.port.in.image.ImageVersionsView;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record ImageVersionsJson(String repository, String currentTag, String variant, boolean floating, boolean pickable,
        String checkedAt, String error, String retryAt, List<Tag> tags) {

    public ImageVersionsJson(ImageVersionsView view) {
        this(view.repository(), view.currentTag().orElse(null), view.variant().orElse(null), view.floating(), view.pickable(),
                view.checkedAt().toString(), view.error().orElse(null), view.retryAt().map(Instant::toString).orElse(null),
                view.tags().stream().map(Tag::new).toList());
    }

    public ImageVersionsJson {
        Objects.requireNonNull(repository, "repository");
        tags = List.copyOf(Objects.requireNonNull(tags, "tags"));
    }

    public record Tag(String tag, String image, String published, String kind, int rank, boolean current, boolean shownByDefault) {

        public Tag(ImageTagView view) {
            this(view.tag(), view.image(), view.published().map(Instant::toString).orElse(null), view.kind().name().toLowerCase(),
                    view.rank(), view.current(), view.shownByDefault());
        }
    }
}
