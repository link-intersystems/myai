package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.HttpResult;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

final class OllamaJobs {

    private final Map<String, Map<String, JobProgress>> progressByService = new ConcurrentHashMap<>();

    boolean start(String service, String key, Function<Consumer<JobProgress>, HttpResult> job) {
        Map<String, JobProgress> progress = progressByService.computeIfAbsent(service, ignored -> new ConcurrentHashMap<>());
        if (progress.putIfAbsent(key, new JobProgress("starting")) != null) {
            return false;
        }
        Thread.ofVirtual().name("ollama-" + key).start(() -> run(progress, key, job));
        return true;
    }

    Map<String, JobProgress> progressOf(String service) {
        return new TreeMap<>(progressByService.getOrDefault(service, Map.of()));
    }

    boolean anyRunning(String service) {
        return progressOf(service).values().stream().anyMatch(progress -> !progress.failed());
    }

    void dismiss(String service, String key) {
        progressByService.getOrDefault(service, Map.of()).remove(key);
    }

    private void run(Map<String, JobProgress> progress, String key, Function<Consumer<JobProgress>, HttpResult> job) {
        try {
            HttpResult result = job.apply(status -> progress.put(key, status));
            boolean failureReported = progress.getOrDefault(key, new JobProgress("")).failed();
            if (failureReported) {
                return;
            }
            if (result.isSuccess()) {
                progress.remove(key);
            } else {
                progress.put(key, new JobProgress("error: Ollama answered " + result.status() + ": " + result.body(), 0, 0, true));
            }
        } catch (RuntimeException e) {
            progress.put(key, new JobProgress("error: " + e.getMessage(), 0, 0, true));
        }
    }
}
