package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.port.in.profile.LlmProfileChoices;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitch;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchId;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchStep;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import java.util.List;
import java.util.Optional;

final class RunningSwitch implements SwitchLlmProfilePort {

    private Optional<LlmProfileSwitch> running = Optional.empty();

    void startTo(String profileName) {
        running = Optional.of(new LlmProfileSwitch(new LlmProfileSwitchId("switch-1"), new LlmProfileId("profile"),
                new LlmProfileName(profileName), List.of(new LlmProfileSwitchStep("Start Ollama"))));
    }

    @Override
    public Optional<LlmProfileSwitch> switchTo(Optional<LlmProfileId> profile) {
        throw new UnsupportedOperationException("Backups never switch LLM profiles");
    }

    @Override
    public Optional<LlmProfileSwitch> progress() {
        return running;
    }

    @Override
    public Optional<LlmProfileSwitch> inProgress() {
        return running;
    }

    @Override
    public LlmProfileChoices choices() {
        return new LlmProfileChoices(true, List.of());
    }
}
