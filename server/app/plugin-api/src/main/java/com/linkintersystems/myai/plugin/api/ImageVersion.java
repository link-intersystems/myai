package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Objects;

public record ImageVersion(List<Long> numbers) implements Comparable<ImageVersion> {

    public ImageVersion {
        numbers = List.copyOf(Objects.requireNonNull(numbers, "numbers"));
        if (numbers.isEmpty()) {
            throw new IllegalArgumentException("An image version needs at least one number");
        }
        if (numbers.stream().anyMatch(number -> number < 0)) {
            throw new IllegalArgumentException("Image version numbers must not be negative: " + numbers);
        }
    }

    @Override
    public int compareTo(ImageVersion other) {
        int commonLength = Math.min(numbers.size(), other.numbers.size());
        for (int index = 0; index < commonLength; index++) {
            int compared = Long.compare(numbers.get(index), other.numbers.get(index));
            if (compared != 0) {
                return compared;
            }
        }
        return Integer.compare(numbers.size(), other.numbers.size());
    }
}
