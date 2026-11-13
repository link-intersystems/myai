package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

final class OllamaPulls {

    private final Map<String, Map<String, String>> progressByService = new ConcurrentHashMap<>();

    boolean start(String service, String model, ServiceConnection connection) {
        Map<String, String> progress = progressByService.computeIfAbsent(service, key -> new ConcurrentHashMap<>());
        if (progress.putIfAbsent(model, "starting") != null) {
            return false;
        }
        Thread.ofVirtual().name("ollama-pull-" + model).start(() -> pull(progress, model, connection));
        return true;
    }

    Map<String, String> progressOf(String service) {
        return new TreeMap<>(progressByService.getOrDefault(service, Map.of()));
    }

    private void pull(Map<String, String> progress, String model, ServiceConnection connection) {
        try {
            HttpResult result = new OllamaApi(connection).pull(model, status -> progress.put(model, status));
            if (result.isSuccess() && !progress.getOrDefault(model, "").startsWith("error")) {
                progress.remove(model);
            } else if (!result.isSuccess()) {
                progress.put(model, "error: Ollama answered " + result.status());
            }
        } catch (RuntimeException e) {
            progress.put(model, "error: " + e.getMessage());
        }
    }

    void dismiss(String service, String model) {
        progressByService.getOrDefault(service, Map.of()).remove(model);
    }
}
