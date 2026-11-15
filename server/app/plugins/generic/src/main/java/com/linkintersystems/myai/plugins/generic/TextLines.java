package com.linkintersystems.myai.plugins.generic;

import java.util.List;
import java.util.Objects;

record TextLines(String text) {

    TextLines {
        Objects.requireNonNull(text, "text");
    }

    List<String> lines() {
        return text.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }
}
