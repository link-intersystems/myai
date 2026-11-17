package com.linkintersystems.myai.port.in.profile;

import java.util.Objects;
import java.util.Optional;

public record LlmProfileSwitchStep(String description, LlmProfileSwitchStepState state, Optional<String> failure) {

    public LlmProfileSwitchStep {
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(failure, "failure");
        if (failure.isPresent() != (state == LlmProfileSwitchStepState.FAILED)) {
            throw new IllegalArgumentException("Exactly a failed step has a failure");
        }
    }

    public LlmProfileSwitchStep(String description) {
        this(description, LlmProfileSwitchStepState.PENDING, Optional.empty());
    }

    public LlmProfileSwitchStep running() {
        return new LlmProfileSwitchStep(description, LlmProfileSwitchStepState.RUNNING, Optional.empty());
    }

    public LlmProfileSwitchStep done() {
        return new LlmProfileSwitchStep(description, LlmProfileSwitchStepState.DONE, Optional.empty());
    }

    public LlmProfileSwitchStep failed(String reason) {
        return new LlmProfileSwitchStep(description, LlmProfileSwitchStepState.FAILED, Optional.of(Objects.requireNonNull(reason, "reason")));
    }

    public boolean isFinished() {
        return state == LlmProfileSwitchStepState.DONE || state == LlmProfileSwitchStepState.FAILED;
    }
}
