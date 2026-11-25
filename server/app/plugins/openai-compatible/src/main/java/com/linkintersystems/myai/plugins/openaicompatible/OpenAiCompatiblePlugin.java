package com.linkintersystems.myai.plugins.openaicompatible;

import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import java.util.List;

public final class OpenAiCompatiblePlugin implements LlmServicePlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new OpenAiCompatibleServiceType());
    }
}
