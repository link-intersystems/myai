package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileWarning;
import java.util.List;
import java.util.Optional;

public interface LlmProfilesPort {

    LlmProfilesView profiles();

    boolean enabled();

    List<LlmProfileWarning> warnings(LlmProfileDraft draft);

    LlmProfileId create(LlmProfileDraft draft);

    Optional<LlmProfileSwitch> edit(LlmProfileId id, LlmProfileDraft draft);

    void remove(LlmProfileId id);

    void enable(boolean enabled);
}
