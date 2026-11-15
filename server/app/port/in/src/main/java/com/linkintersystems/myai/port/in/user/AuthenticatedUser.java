package com.linkintersystems.myai.port.in.user;

import java.util.Objects;

public record AuthenticatedUser(String name, boolean admin) {

    public AuthenticatedUser {
        Objects.requireNonNull(name, "name");
    }
}
