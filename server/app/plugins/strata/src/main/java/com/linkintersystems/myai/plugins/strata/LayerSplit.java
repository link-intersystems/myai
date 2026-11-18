package com.linkintersystems.myai.plugins.strata;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

record LayerSplit(String text) {

    static final Pattern FORMAT = Pattern.compile("auto|\\d{1,3}(,\\d{1,3})*");

    private static final String AUTOMATIC = "auto";

    LayerSplit {
        Objects.requireNonNull(text, "text");
    }

    boolean appliesTo(int gpus) {
        return gpus > 1 && !text.isEmpty() && fits(gpus);
    }

    boolean fits(int gpus) {
        if (text.isEmpty() || text.equals(AUTOMATIC)) {
            return true;
        }
        return FORMAT.matcher(text).matches() && firstLayersFit(gpus);
    }

    private boolean firstLayersFit(int gpus) {
        int[] firstLayers = Arrays.stream(text.split(",")).mapToInt(Integer::parseInt).toArray();
        return firstLayers.length == gpus - 1 && firstLayers[0] > 0 && isRising(firstLayers);
    }

    private boolean isRising(int[] layers) {
        return IntStream.range(1, layers.length).allMatch(index -> layers[index] > layers[index - 1]);
    }
}
