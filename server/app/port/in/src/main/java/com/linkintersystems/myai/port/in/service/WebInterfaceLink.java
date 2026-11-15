package com.linkintersystems.myai.port.in.service;

import java.util.Objects;

public record WebInterfaceLink(String name, String title) {

    public WebInterfaceLink {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(title, "title");
    }
}
