package com.linkintersystems.myai.plugin.api;

import java.util.List;

public non-sealed interface LlmServicePlugin extends MyaiPlugin {

    List<LlmServiceType> llmServiceTypes();
}
