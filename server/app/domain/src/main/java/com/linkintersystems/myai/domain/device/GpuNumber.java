package com.linkintersystems.myai.domain.device;

public record GpuNumber(int value) {

    public GpuNumber {
        if (value < 0) {
            throw new IllegalArgumentException("A GPU number is 0 or higher: " + value);
        }
    }

    public String label() {
        return "GPU " + value;
    }
}
