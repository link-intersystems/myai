package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

public record LlmProfileSwitch(LlmProfileSwitchId id, LlmProfileId profile, LlmProfileName profileName,
        List<LlmProfileSwitchStep> steps) {

    public LlmProfileSwitch {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(profileName, "profileName");
        steps = List.copyOf(Objects.requireNonNull(steps, "steps"));
    }

    public boolean running() {
        return !steps.stream().allMatch(LlmProfileSwitchStep::isFinished);
    }

    public boolean failed() {
        return steps.stream().anyMatch(step -> step.state() == LlmProfileSwitchStepState.FAILED);
    }

    public LlmProfileSwitch withStep(int index, UnaryOperator<LlmProfileSwitchStep> change) {
        Objects.requireNonNull(change, "change");
        List<LlmProfileSwitchStep> changed = new ArrayList<>(steps);
        changed.set(Objects.checkIndex(index, steps.size()), change.apply(steps.get(index)));
        return new LlmProfileSwitch(id, profile, profileName, changed);
    }
}
