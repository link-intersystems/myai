package com.linkintersystems.myai.plugin.api;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ImageTagClassifier {

    private static final Set<String> FLOATING_TAGS = Set.of("latest", "main");
    private static final Pattern VERSIONED_TAG = Pattern.compile("(?<version>\\d{1,18}(?:\\.\\d{1,18})*)(?:-(?<variant>.+))?");

    public Optional<ImageTag> classify(String tag) {
        Objects.requireNonNull(tag, "tag");
        if (FLOATING_TAGS.contains(tag)) {
            return Optional.of(new ImageTag.Floating(tag));
        }
        Matcher versioned = VERSIONED_TAG.matcher(tag);
        if (!versioned.matches()) {
            return Optional.empty();
        }
        return Optional.of(new ImageTag.Versioned(tag, variantOf(versioned), versionOf(versioned)));
    }

    private String variantOf(Matcher versioned) {
        return Objects.requireNonNullElse(versioned.group("variant"), "");
    }

    private ImageVersion versionOf(Matcher versioned) {
        List<Long> numbers = Arrays.stream(versioned.group("version").split("\\.")).map(Long::valueOf).toList();
        return new ImageVersion(numbers);
    }
}
