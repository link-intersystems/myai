package com.linkintersystems.myai.domain.throughput;

public record TokenRate(double tokensPerSecond) {

    public TokenRate {
        if (!(tokensPerSecond > 0) || Double.isInfinite(tokensPerSecond)) {
            throw new IllegalArgumentException("A token rate must be positive and finite: " + tokensPerSecond);
        }
    }
}
