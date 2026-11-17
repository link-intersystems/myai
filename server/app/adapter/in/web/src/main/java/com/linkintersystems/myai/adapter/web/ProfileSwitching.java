package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.profile.LlmProfileChoices;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitch;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import java.util.Objects;
import java.util.Optional;

public final class ProfileSwitching {

    private final SwitchLlmProfilePort switcher;
    private final ProfileSwitchSession session;

    ProfileSwitching(SwitchLlmProfilePort switcher, ProfileSwitchSession session) {
        this.switcher = Objects.requireNonNull(switcher, "switcher");
        this.session = Objects.requireNonNull(session, "session");
    }

    public LlmProfileChoices choices() {
        return switcher.choices();
    }

    public boolean running() {
        return switcher.inProgress().isPresent();
    }

    public Optional<LlmProfileSwitch> own() {
        return switcher.progress().filter(session::startedHere);
    }

    public Optional<LlmProfileSwitch> others() {
        return switcher.inProgress().filter(run -> !session.startedHere(run));
    }
}
