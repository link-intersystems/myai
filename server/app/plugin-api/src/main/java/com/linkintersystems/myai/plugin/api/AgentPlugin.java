package com.linkintersystems.myai.plugin.api;

import java.util.List;

public non-sealed interface AgentPlugin extends MyaiPlugin {

    List<AgentSupport> agentSupports();
}
