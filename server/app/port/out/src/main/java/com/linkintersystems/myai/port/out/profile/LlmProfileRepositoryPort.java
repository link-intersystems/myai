package com.linkintersystems.myai.port.out.profile;

import com.linkintersystems.myai.domain.profile.LlmProfiles;

public interface LlmProfileRepositoryPort {

    LlmProfiles load();

    void save(LlmProfiles profiles);
}
