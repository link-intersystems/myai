package com.linkintersystems.myai.plugins.agentopencode;

import com.linkintersystems.myai.plugin.api.AgentPlugin;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import java.util.List;

public final class OpenCodePlugin implements AgentPlugin {

    @Override
    public List<AgentSupport> agentSupports() {
        return List.of(new OpenCodeSupport());
    }
}
