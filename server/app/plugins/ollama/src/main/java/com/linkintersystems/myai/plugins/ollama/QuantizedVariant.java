package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.util.Objects;

final class QuantizedVariant {

    private static final HttpResult CANCELLED = new HttpResult(499, "cancelled");

    private final OllamaApi api;
    private final PageContext context;
    private final OllamaSettings settings;

    QuantizedVariant(OllamaApi api, PageContext context, OllamaSettings settings) {
        this.api = Objects.requireNonNull(api, "api");
        this.context = Objects.requireNonNull(context, "context");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    HttpResult create(String name, String from, VariantChanges changes, JobStatus status) {
        String quantization = changes.quantization().orElseThrow();
        status.report(new JobProgress("reading " + from));
        ModelSource source = api.source(from, new ModelsStorage(settings));
        status.report(new JobProgress("starting llama.cpp (its first run pulls the image)"));
        QuantizeLog log = new QuantizeLog(status, quantization);
        TaskResult result = context.runTask(new QuantizeTask(settings).spec(source, quantization), log::read);
        if (result.cancelled() || status.cancelled()) {
            return CANCELLED;
        }
        if (!result.succeeded()) {
            throw new IllegalStateException("llama.cpp quantize failed with exit code " + result.exitCode() + ": " + log.lastLines());
        }
        String digest = log.digest().orElseThrow(
                () -> new IllegalStateException("llama.cpp quantize reported no model file: " + log.lastLines()));
        return api.createFromBlob(name, digest, source, changes, status);
    }
}
