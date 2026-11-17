package com.linkintersystems.myai.port.out.profile;

import com.linkintersystems.myai.domain.profile.LlmProfiles;
import java.util.Objects;

public class LlmProfileRepositoryPortMock implements LlmProfileRepositoryPort {

    private LlmProfiles profiles = LlmProfiles.NONE;

    @Override
    public LlmProfiles load() {
        return profiles;
    }

    @Override
    public void save(LlmProfiles profiles) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }
}
