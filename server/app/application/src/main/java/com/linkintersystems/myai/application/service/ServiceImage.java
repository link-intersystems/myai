package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.ImageTag;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import java.util.Objects;
import java.util.Optional;

record ServiceImage(LlmService service, ImageReference image, ManagedLlmServiceType type) {

    ServiceImage {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(type, "type");
    }

    ImageRepository repository() {
        return image.repository();
    }

    Optional<String> floatingTag() {
        if (!(type instanceof ImageVersioning versioning)) {
            return Optional.empty();
        }
        return image.tag().filter(tag -> versioning.imageTag(tag).filter(ImageTag.Floating.class::isInstance).isPresent());
    }
}
