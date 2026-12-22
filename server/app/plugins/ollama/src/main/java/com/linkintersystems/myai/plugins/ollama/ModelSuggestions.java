package com.linkintersystems.myai.plugins.ollama;

import java.util.List;

final class ModelSuggestions {

    List<String> names() {
        return List.of("qwen3-coder:30b", "qwen3.6:35b-a3b", "devstral:24b", "gpt-oss:20b", "llama3.3:70b", "phi4-reasoning:14b");
    }
}
