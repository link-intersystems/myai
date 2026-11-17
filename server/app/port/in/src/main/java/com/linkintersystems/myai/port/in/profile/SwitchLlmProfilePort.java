package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import java.util.Optional;

public interface SwitchLlmProfilePort {

    Optional<LlmProfileSwitch> switchTo(Optional<LlmProfileId> profile);

    Optional<LlmProfileSwitch> progress();

    Optional<LlmProfileSwitch> inProgress();

    LlmProfileChoices choices();
}
