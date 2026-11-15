package com.linkintersystems.myai.domain.containerfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class PathSegments {

    private final String path;

    PathSegments(String path) {
        this.path = Objects.requireNonNull(path, "path");
    }

    List<String> normalized() {
        List<String> segments = new ArrayList<>();
        for (String segment : path.split("/")) {
            if (segment.equals("..")) {
                if (!segments.isEmpty()) {
                    segments.removeLast();
                }
            } else if (!segment.isEmpty() && !segment.equals(".")) {
                segments.add(segment);
            }
        }
        return List.copyOf(segments);
    }
}
