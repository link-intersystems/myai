package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

final class QuantizeTask {

    static final String HASHING = "myai-hashing";
    static final String QUANTIZED = "myai-quantized ";
    private static final int UNUSED_PORT = 80;
    private static final String SCRIPT = """
            set -u
            in="$1"; type="$2"; blobs="$3"; out="$blobs/myai-quantize-$4.partial"
            quantize=$(command -v llama-quantize || echo /app/llama-quantize)
            child=
            trap 'kill "$child" 2>/dev/null; rm -f "$out" "$out.sha256"; exit 143' TERM INT
            "$quantize" --allow-requantize "$in" "$out" "$type" & child=$!
            wait "$child" || { rm -f "$out"; exit 1; }
            echo myai-hashing
            sha256sum "$out" > "$out.sha256" & child=$!
            wait "$child" || { rm -f "$out" "$out.sha256"; exit 1; }
            digest=$(cut -d ' ' -f 1 "$out.sha256")
            rm -f "$out.sha256"
            mv "$out" "$blobs/sha256-$digest"
            echo "myai-quantized sha256:$digest"
            """;

    private final OllamaSettings settings;

    QuantizeTask(OllamaSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    ContainerSpec spec(ModelSource source, String quantization) {
        ModelsStorage storage = new ModelsStorage(settings);
        ContainerSpec.Builder spec = new ContainerSpec.Builder(settings.quantizeImage(), UNUSED_PORT)
                .entrypoint(List.of("sh", "-c", SCRIPT, "quantize", source.ggufPath(), quantization.toUpperCase(Locale.ROOT),
                        storage.blobsDirectory(), UUID.randomUUID().toString()))
                .stopTimeout(Duration.ofSeconds(30));
        storage.mountInto(spec);
        return spec.build();
    }
}
