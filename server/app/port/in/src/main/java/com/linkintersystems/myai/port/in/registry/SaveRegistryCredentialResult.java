package com.linkintersystems.myai.port.in.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredentialSummary;
import java.util.Objects;

public sealed interface SaveRegistryCredentialResult {

    record Saved(RegistryCredentialSummary credential) implements SaveRegistryCredentialResult {

        public Saved {
            Objects.requireNonNull(credential, "credential");
        }
    }

    record Invalid(String field, String message) implements SaveRegistryCredentialResult {

        public Invalid {
            Objects.requireNonNull(field, "field");
            Objects.requireNonNull(message, "message");
        }
    }

    record LoginFailed(String reason) implements SaveRegistryCredentialResult {

        public LoginFailed {
            Objects.requireNonNull(reason, "reason");
        }
    }

    record RegistryUnreachable(String reason) implements SaveRegistryCredentialResult {

        public RegistryUnreachable {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
