package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;
import java.util.Optional;

record VariantChanges(Optional<Integer> contextLength, Optional<Integer> batchSize, Optional<String> quantization) {

    VariantChanges {
        Objects.requireNonNull(contextLength, "contextLength");
        Objects.requireNonNull(batchSize, "batchSize");
        Objects.requireNonNull(quantization, "quantization");
    }

    boolean changesParameters() {
        return contextLength.isPresent() || batchSize.isPresent();
    }

    boolean isEmpty() {
        return !changesParameters() && quantization.isEmpty();
    }
}
