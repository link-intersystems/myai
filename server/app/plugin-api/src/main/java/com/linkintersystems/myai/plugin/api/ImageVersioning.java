package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface ImageVersioning {

    Settings withImage(Settings settings, String image);

    default String imageField() {
        return "image";
    }

    default Optional<ImageTag> imageTag(String tag) {
        return new ImageTagClassifier().classify(tag);
    }
}
