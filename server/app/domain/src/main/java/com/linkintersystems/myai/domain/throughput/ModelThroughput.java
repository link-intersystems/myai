package com.linkintersystems.myai.domain.throughput;

import java.util.Objects;

public record ModelThroughput(String model, TokenRate last, TokenRate average, int samples) {

    public ModelThroughput {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(last, "last");
        Objects.requireNonNull(average, "average");
        if (samples < 1) {
            throw new IllegalArgumentException("A throughput needs at least one sample: " + samples);
        }
    }
}
