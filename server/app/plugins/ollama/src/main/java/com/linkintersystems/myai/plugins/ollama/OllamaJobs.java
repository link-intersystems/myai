package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.HttpResult;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

final class OllamaJobs {

    private final Map<String, Map<String, JobProgress>> progressByService = new ConcurrentHashMap<>();
    private final Set<JobId> cancellable = ConcurrentHashMap.newKeySet();
    private final Set<JobId> cancelled = ConcurrentHashMap.newKeySet();

    boolean start(String service, String key, Function<JobStatus, HttpResult> job) {
        return launch(new JobId(service, key), job, false);
    }

    boolean startCancellable(String service, String key, Function<JobStatus, HttpResult> job) {
        return launch(new JobId(service, key), job, true);
    }

    Map<String, JobProgress> progressOf(String service) {
        return new TreeMap<>(progressByService.getOrDefault(service, Map.of()));
    }

    boolean anyRunning(String service) {
        return progressOf(service).values().stream().anyMatch(progress -> !progress.failed());
    }

    Set<String> cancellableJobs(String service) {
        Set<String> keys = new TreeSet<>();
        progressOf(service).forEach((key, progress) -> {
            JobId id = new JobId(service, key);
            if (!progress.failed() && cancellable.contains(id) && !cancelled.contains(id)) {
                keys.add(key);
            }
        });
        return keys;
    }

    boolean cancel(String service, String key) {
        if (!cancellableJobs(service).contains(key)) {
            return false;
        }
        cancelled.add(new JobId(service, key));
        progressMapOf(service).computeIfPresent(key,
                (ignored, progress) -> new JobProgress("cancelling", progress.completed(), progress.total(), false));
        return true;
    }

    void dismiss(String service, String key) {
        progressByService.getOrDefault(service, Map.of()).remove(key);
    }

    private boolean launch(JobId id, Function<JobStatus, HttpResult> job, boolean canBeCancelled) {
        Map<String, JobProgress> progress = progressMapOf(id.service());
        if (progress.putIfAbsent(id.key(), new JobProgress("starting")) != null) {
            return false;
        }
        if (canBeCancelled) {
            cancellable.add(id);
        }
        Thread.ofVirtual().name("ollama-" + id.key()).start(() -> run(progress, id, job));
        return true;
    }

    private Map<String, JobProgress> progressMapOf(String service) {
        return progressByService.computeIfAbsent(service, ignored -> new ConcurrentHashMap<>());
    }

    private void run(Map<String, JobProgress> progress, JobId id, Function<JobStatus, HttpResult> job) {
        try {
            HttpResult result = job.apply(statusOf(progress, id));
            finish(progress, id, result);
        } catch (RuntimeException e) {
            progress.put(id.key(), new JobProgress("error: " + e.getMessage(), 0, 0, true));
        } finally {
            cancellable.remove(id);
            cancelled.remove(id);
        }
    }

    private JobStatus statusOf(Map<String, JobProgress> progress, JobId id) {
        return new JobStatus() {
            @Override
            public void report(JobProgress status) {
                progress.compute(id.key(), (key, previous) -> cancelled() ? previous : status);
            }

            @Override
            public boolean cancelled() {
                return cancelled.contains(id);
            }
        };
    }

    private void finish(Map<String, JobProgress> progress, JobId id, HttpResult result) {
        boolean failureReported = progress.getOrDefault(id.key(), new JobProgress("")).failed();
        if (failureReported) {
            return;
        }
        if (cancelled.contains(id) || result.isSuccess()) {
            progress.remove(id.key());
        } else {
            progress.put(id.key(), new JobProgress("error: Ollama answered " + result.status() + ": " + result.body(), 0, 0, true));
        }
    }

    private record JobId(String service, String key) {
    }
}
