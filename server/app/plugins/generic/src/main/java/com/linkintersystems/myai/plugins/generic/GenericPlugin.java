package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import java.util.List;

public final class GenericPlugin implements LlmServicePlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new GenericServiceType());
    }
}
