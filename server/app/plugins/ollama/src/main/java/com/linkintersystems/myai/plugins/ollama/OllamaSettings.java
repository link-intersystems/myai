package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

final class OllamaSettings {

    static final String IMAGE = "image";
    static final String CONTEXT_LENGTH = "context-length";
    static final String PARALLEL = "parallel";
    static final String MAX_LOADED_MODELS = "max-loaded-models";
    static final String KEEP_ALIVE = "keep-alive";
    static final String FLASH_ATTENTION = "flash-attention";
    static final String KV_CACHE_TYPE = "kv-cache-type";
    static final String MODELS_PATH = "models-path";
    static final String QUANTIZED_VARIANTS = "quantized-variants";
    static final List<String> QUANTIZATIONS = List.of("q4_K_M", "q4_K_S", "q8_0");

    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");
    private static final Pattern KEEP_ALIVE_FORMAT = Pattern.compile("-1|0|\\d+[smh]");
    static final List<String> CONTEXT_LENGTHS = List.of("32768", "65536", "98304", "131072", "163840", "196608", "229376", "262144",
            "327680", "393216", "458752", "524288");
    private static final List<String> KV_CACHE_TYPES = List.of("f16", "q8_0", "q4_0");

    private final Settings settings;

    OllamaSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String image() {
        return value(IMAGE);
    }

    String value(String key) {
        return settings.get(key).orElse("");
    }

    boolean quantizedVariants() {
        return !value(QUANTIZED_VARIANTS).equals("false");
    }

    boolean flashAttention() {
        return Boolean.parseBoolean(value(FLASH_ATTENTION));
    }

    Optional<String> modelsPath() {
        return settings.get(MODELS_PATH).filter(path -> !path.isBlank());
    }

    Map<String, Object> variables() {
        Map<String, Object> variables = new LinkedHashMap<>(settings.values());
        variables.put("kvCacheTypes", KV_CACHE_TYPES);
        variables.put("contextLengths", CONTEXT_LENGTHS);
        variables.put("quantizedVariantsOn", quantizedVariants());
        variables.put("flashAttentionOn", flashAttention());
        return variables;
    }

    Validated parse(FormData form) {
        List<String> errors = new ArrayList<>();
        Settings parsed = settings
                .with(IMAGE, checked(form, IMAGE, IMAGE_FORMAT.asMatchPredicate()::test, "Image must be a Docker image name", errors))
                .with(CONTEXT_LENGTH, checked(form, CONTEXT_LENGTH, text -> isBetween(text, 512, 1_048_576), "Context length must be 512 to 1048576", errors))
                .with(PARALLEL, checked(form, PARALLEL, text -> isBetween(text, 1, 16), "Parallel requests must be 1 to 16", errors))
                .with(MAX_LOADED_MODELS, checked(form, MAX_LOADED_MODELS, text -> isBetween(text, 1, 8), "Loaded models must be 1 to 8", errors))
                .with(KEEP_ALIVE, checked(form, KEEP_ALIVE, KEEP_ALIVE_FORMAT.asMatchPredicate()::test, "Keep alive must be -1, 0 or a duration like 30m", errors))
                .with(KV_CACHE_TYPE, checked(form, KV_CACHE_TYPE, KV_CACHE_TYPES::contains, "Unknown KV cache type", errors))
                .with(FLASH_ATTENTION, String.valueOf(form.first(FLASH_ATTENTION).isPresent()))
                .with(QUANTIZED_VARIANTS, String.valueOf(form.first(QUANTIZED_VARIANTS).isPresent()))
                .with(MODELS_PATH, checked(form, MODELS_PATH, text -> text.isEmpty() || (text.startsWith("/") && !text.contains("..")),
                        "Models path must be empty or an absolute host path", errors));
        return new Validated(parsed, errors);
    }

    private String checked(FormData form, String key, Check check, String error, List<String> errors) {
        String text = form.first(key).orElse("").strip();
        if (!check.accepts(text)) {
            errors.add(error);
        }
        return text;
    }

    private boolean isBetween(String text, int min, int max) {
        try {
            int number = Integer.parseInt(text);
            return number >= min && number <= max;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private interface Check {

        boolean accepts(String text);
    }

    record Validated(Settings settings, List<String> errors) {

        boolean isValid() {
            return errors.isEmpty();
        }
    }
}
