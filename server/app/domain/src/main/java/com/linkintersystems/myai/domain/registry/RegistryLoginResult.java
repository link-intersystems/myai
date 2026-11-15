package com.linkintersystems.myai.domain.registry;

import java.util.Objects;

public sealed interface RegistryLoginResult {

    record Accepted() implements RegistryLoginResult {
    }

    record Rejected(String reason) implements RegistryLoginResult {

        public Rejected {
            Objects.requireNonNull(reason, "reason");
        }
    }

    record Unreachable(String reason) implements RegistryLoginResult {

        public Unreachable {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
