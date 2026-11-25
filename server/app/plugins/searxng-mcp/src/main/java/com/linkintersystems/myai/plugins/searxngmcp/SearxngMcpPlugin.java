package com.linkintersystems.myai.plugins.searxngmcp;

import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import java.util.List;

public final class SearxngMcpPlugin implements LlmServicePlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new SearxngMcpServiceType());
    }
}
