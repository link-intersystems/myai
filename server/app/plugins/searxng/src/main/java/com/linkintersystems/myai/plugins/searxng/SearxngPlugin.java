package com.linkintersystems.myai.plugins.searxng;

import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.List;

public final class SearxngPlugin implements MyaiPlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new SearxngServiceType());
    }
}
