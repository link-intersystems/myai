package com.linkintersystems.myai.adapter.web;

import java.util.Objects;

public record ThrottleView(String state, String title) {

    public ThrottleView {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(title, "title");
    }

    public boolean known() {
        return !state.equals("unknown");
    }
}
