package com.linkintersystems.myai.port.in.user;

import java.util.Objects;

public sealed interface RegistrationOutcome {

    record Active() implements RegistrationOutcome {
    }

    record AwaitingApproval() implements RegistrationOutcome {
    }

    record Rejected(String reason) implements RegistrationOutcome {

        public Rejected {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
