package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.List;

public final class StrataPlugin implements MyaiPlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new StrataServiceType());
    }
}
