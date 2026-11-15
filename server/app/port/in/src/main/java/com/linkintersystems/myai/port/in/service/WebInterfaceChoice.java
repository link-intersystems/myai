package com.linkintersystems.myai.port.in.service;

import java.util.Objects;

public record WebInterfaceChoice(String name, String title, boolean exported) {

    public WebInterfaceChoice {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(title, "title");
    }
}
