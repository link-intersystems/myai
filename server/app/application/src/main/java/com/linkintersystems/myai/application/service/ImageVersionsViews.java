package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.ImageUpdateFailure;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.plugin.api.ImageTag;
import com.linkintersystems.myai.plugin.api.ImageVersion;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.port.in.image.ImageTagKind;
import com.linkintersystems.myai.port.in.image.ImageTagView;
import com.linkintersystems.myai.port.in.image.ImageVersionsView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ImageVersionsViews {

    private static final Comparator<ClassifiedTag> PLUGIN_ORDER = Comparator.comparingInt(ClassifiedTag::kindOrder)
            .thenComparing(ClassifiedTag::version, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(ClassifiedTag::name);

    ImageVersionsView of(ServiceImage image, ImageUpdateCheck check) {
        Optional<ImageVersioning> versioning = Optional.of(image.type()).filter(ImageVersioning.class::isInstance).map(ImageVersioning.class::cast);
        Optional<String> currentTag = image.image().tag();
        Optional<ImageTag> current = currentTag.flatMap(tag -> versioning.flatMap(found -> found.imageTag(tag)));
        List<ClassifiedTag> ordered = check.tags().stream().map(tag -> new ClassifiedTag(tag, versioning.flatMap(found -> found.imageTag(tag.name()))))
                .sorted(PLUGIN_ORDER).toList();
        List<ImageTagView> tags = new ArrayList<>();
        for (int rank = 0; rank < ordered.size(); rank++) {
            ClassifiedTag tag = ordered.get(rank);
            boolean isCurrent = currentTag.filter(tag.name()::equals).isPresent();
            tags.add(new ImageTagView(tag.name(), image.image().withTag(tag.name()).value(), tag.registryTag().published(), tag.kind(), rank, isCurrent,
                    isCurrent || shownByDefault(tag, current)));
        }
        Optional<ImageUpdateFailure> failure = check.failure();
        return new ImageVersionsView(image.repository().toString(), currentTag, variantOf(current),
                current.filter(ImageTag.Floating.class::isInstance).isPresent(), versioning.isPresent(), check.attemptedAt(),
                failure.map(ImageUpdateFailure::reason), failure.flatMap(ImageUpdateFailure::retryAt), tags);
    }

    private boolean shownByDefault(ClassifiedTag tag, Optional<ImageTag> current) {
        return current.map(found -> switch (found) {
            case ImageTag.Versioned versioned -> tag.classified().filter(ImageTag.Versioned.class::isInstance)
                    .map(ImageTag.Versioned.class::cast).filter(candidate -> candidate.variant().equals(versioned.variant())).isPresent();
            case ImageTag.Floating floating -> tag.classified().isPresent();
        }).orElse(true);
    }

    private Optional<String> variantOf(Optional<ImageTag> current) {
        return current.filter(ImageTag.Versioned.class::isInstance).map(ImageTag.Versioned.class::cast).map(ImageTag.Versioned::variant);
    }

    private record ClassifiedTag(RegistryTag registryTag, Optional<ImageTag> classified) {

        ClassifiedTag {
            Objects.requireNonNull(registryTag, "registryTag");
            Objects.requireNonNull(classified, "classified");
        }

        String name() {
            return registryTag.name();
        }

        ImageTagKind kind() {
            return classified.map(tag -> switch (tag) {
                case ImageTag.Versioned versioned -> ImageTagKind.VERSIONED;
                case ImageTag.Floating floating -> ImageTagKind.FLOATING;
            }).orElse(ImageTagKind.UNKNOWN);
        }

        int kindOrder() {
            return kind().ordinal();
        }

        ImageVersion version() {
            return classified.filter(ImageTag.Versioned.class::isInstance).map(ImageTag.Versioned.class::cast)
                    .map(ImageTag.Versioned::version).orElse(null);
        }
    }
}
