package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.Arrays;
import java.util.List;

public final class OllamaPlugin implements MyaiPlugin {

    private final OllamaPulls pulls = new OllamaPulls();

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return Arrays.stream(OllamaBackend.values())
                .<LlmServiceType>map(backend -> new OllamaServiceType(backend, pulls))
                .toList();
    }
}
