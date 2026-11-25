package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import java.util.Arrays;
import java.util.List;

public final class OllamaPlugin implements LlmServicePlugin {

    private final OllamaJobs jobs = new OllamaJobs();

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return Arrays.stream(OllamaBackend.values())
                .<LlmServiceType>map(backend -> new OllamaServiceType(backend, jobs))
                .toList();
    }
}
