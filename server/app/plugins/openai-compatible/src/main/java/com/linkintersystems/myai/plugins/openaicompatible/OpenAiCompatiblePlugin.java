package com.linkintersystems.myai.plugins.openaicompatible;

import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.List;

public final class OpenAiCompatiblePlugin implements MyaiPlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new OpenAiCompatibleServiceType());
    }
}
