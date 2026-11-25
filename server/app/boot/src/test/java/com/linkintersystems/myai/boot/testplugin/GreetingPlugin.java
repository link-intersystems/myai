package com.linkintersystems.myai.boot.testplugin;

import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import java.util.List;

public final class GreetingPlugin implements LlmServicePlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new GreetingServiceType());
    }

    @Override
    public List<String> assets() {
        return List.of("greeting.css");
    }
}
