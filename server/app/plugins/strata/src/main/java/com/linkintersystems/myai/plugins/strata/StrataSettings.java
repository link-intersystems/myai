package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class StrataSettings {

    static final String IMAGE = "image";
    static final String MODEL = "model";
    static final String CONTEXT = "context";
    static final String PARALLEL = "parallel";
    static final String API_KEY = "api-key";
    static final List<String> CONTEXT_LENGTHS = List.of("32768", "65536", "98304", "131072", "163840", "196608", "229376", "262144",
            "327680", "393216", "458752", "524288");
    static final String DATA_PATH = "data-path";
    static final String ROLE_PREFIX = "role-";
    static final List<String> ROLES = List.of("main", "helper");
    static final String KV = "kv";
    static final String DEFAULT_KV = "int8";
    static final List<String> KV_FORMATS = List.of(DEFAULT_KV, "q4_0", "k8v4", "fp16");
    static final EngineOption PROMPT_CACHE = new EngineOption("prompt-cache", Pattern.compile("\\d{1,2}"),
            "Prompt cache must be empty or 0 to 99 checkpoints");
    static final EngineOption PROMPT_CACHE_EVERY = new EngineOption("prompt-cache-every", Pattern.compile("[1-9]\\d{0,6}"),
            "Prompt cache every must be empty or a positive number of tokens");
    static final EngineOption CONVERSATION_CACHE = new EngineOption("conversation-cache-mib", Pattern.compile("\\d{1,7}"),
            "Conversation cache must be empty or 0 to 9999999 MiB");
    static final EngineOption CONVERSATION_CACHE_SLOTS = new EngineOption("conversation-cache-slots", Pattern.compile("\\d{1,3}"),
            "Conversation cache slots must be empty or 0 to 999");
    static final EngineOption CONVERSATION_CACHE_MIN_FREE = new EngineOption("conversation-cache-min-free-mib", Pattern.compile("\\d{1,7}"),
            "Conversation cache min free must be empty or 0 to 9999999 MiB");
    static final EngineOption CONVERSATION_CACHE_MIN_TOKENS = new EngineOption("conversation-cache-min-tokens", Pattern.compile("\\d{1,7}"),
            "Conversation cache min tokens must be empty or 0 to 9999999 tokens");
    static final EngineOption CONVERSATION_CACHE_PARK_GAIN = new EngineOption("conversation-cache-park-gain", Pattern.compile("\\d{1,7}"),
            "Conversation cache park gain must be empty or 0 to 9999999 tokens");
    static final EngineOption CONVERSATION_CACHE_REWIND_KEEP = new EngineOption("conversation-cache-rewind-keep", Pattern.compile("\\d{1,7}"),
            "Conversation cache rewind keep must be empty or 0 to 9999999 tokens");
    static final EngineOption CONVERSATION_CACHE_SWAP_BLOCK = new EngineOption("conversation-cache-swap-block-mib", Pattern.compile("0|[1-9]\\d?|1\\d\\d|2[0-4]\\d|25[0-6]"),
            "Conversation cache swap block must be empty or 0 to 256 MiB");
    static final EngineOption PREFILL = new EngineOption("prefill", Pattern.compile("auto(:[1-9]\\d{0,5})?|[1-9]\\d{0,5}"),
            "Prefill must be empty, auto, auto:<tokens> or a number of tokens");
    static final EngineOption PREFILL_PIPE = new EngineOption("prefill-pipe", Pattern.compile("\\d{1,6}"),
            "Prefill pipe must be empty or a number");
    static final EngineOption EXPERT_CACHE = new EngineOption("expert-cache", Pattern.compile("auto|\\d{1,6}"),
            "Expert cache must be empty, auto or a number");
    static final EngineOption LAYER_SPLIT = new EngineOption("layer-split", LayerSplit.FORMAT,
            "Layer split must be empty, auto or first layers separated by commas");
    static final EngineOption PIPELINE_WINDOWS = new EngineOption("pipeline-windows", Pattern.compile("[0-2]"),
            "Pipeline windows must be empty, 0, 1 or 2");
    static final EngineOption RESIDENT_BUDGET = new EngineOption("resident-budget-gib", Pattern.compile("[1-9]\\d{0,3}"),
            "Resident budget must be empty or 1 to 9999 GiB");
    static final EngineOption SPEC = new EngineOption("spec", Pattern.compile("[1-9]\\d?"),
            "Spec must be empty or 1 to 99 tokens");
    static final EngineOption SPEC_MIN_P = new EngineOption("spec-min-p", Pattern.compile("0(\\.\\d{1,6})?|1(\\.0{1,6})?"),
            "Spec min p must be empty or a number from 0 to 1");
    static final EngineOption PREFILL_CPU_SHARE = new EngineOption("STRATA_PREFILL_CPU_SHARE",
            Pattern.compile("auto|0(\\.\\d{1,6})?|1(\\.0{1,6})?"), "CPU prefill share must be empty, auto or a number from 0 to 1");
    static final EngineOption HC_Q8 = new EngineOption("STRATA_HC_Q8", Pattern.compile("[01]"), "HC Q8 must be empty, 0 or 1");
    static final EngineOption KVA = new EngineOption("STRATA_KVA", Pattern.compile("[01]"), "KVA must be empty, 0 or 1");
    static final EngineOption ROUTE_PRIOR = new EngineOption("STRATA_ROUTE_PRIOR", Pattern.compile("\\d{1,2}(\\.\\d{1,3})?"),
            "Route prior must be empty or a number from 0 to 99.999");
    static final EngineOption ROUTE_TAIL_SKIP = new EngineOption("STRATA_ROUTE_TAIL_SKIP", Pattern.compile("\\d"),
            "Route tail skip must be empty or a rank from 0 to 9");
    static final EngineOption UNDECLARED_TOOL_CALLS = new EngineOption("STRATA_UNDECLARED_TOOL_CALLS", Pattern.compile("text|call"),
            "Undeclared tool calls must be empty, text or call");

    private static final int PRESET_HASH_BYTES = 4;
    private static final List<EngineOption> ENGINE_OPTIONS = List.of(PROMPT_CACHE, PROMPT_CACHE_EVERY, CONVERSATION_CACHE, CONVERSATION_CACHE_SLOTS,
            CONVERSATION_CACHE_MIN_FREE, CONVERSATION_CACHE_MIN_TOKENS, CONVERSATION_CACHE_PARK_GAIN, CONVERSATION_CACHE_REWIND_KEEP, CONVERSATION_CACHE_SWAP_BLOCK,
            PREFILL, PREFILL_PIPE,
            EXPERT_CACHE, RESIDENT_BUDGET, LAYER_SPLIT, PIPELINE_WINDOWS, SPEC, SPEC_MIN_P,
            PREFILL_CPU_SHARE, HC_Q8, KVA, ROUTE_PRIOR, ROUTE_TAIL_SKIP, UNDECLARED_TOOL_CALLS);
    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");

    private final Settings settings;

    StrataSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String value(String key) {
        return settings.get(key).orElse("");
    }

    StrataModel model() {
        return new StrataModel(value(MODEL));
    }

    String modelLabel() {
        return new StrataCatalog().find(value(MODEL)).map(CatalogModel::label).orElse(value(MODEL));
    }

    int requestsAtOnce() {
        return Integer.parseInt(value(PARALLEL)) + 1;
    }

    Optional<String> dataPath() {
        return settings.get(DATA_PATH).filter(path -> !path.isBlank());
    }

    Optional<Secret> apiKey() {
        return settings.secret(API_KEY);
    }

    List<GpuRole> roles(List<LlmDevice> assigned) {
        List<LlmDevice> gpus = assigned.stream().filter(device -> device.kind() != LlmDeviceKind.CPU)
                .sorted(Comparator.comparing(LlmDevice::id)).toList();
        return IntStream.range(0, gpus.size())
                .mapToObj(card -> new GpuRole(gpus.get(card), card, roleOf(gpus.get(card), card)))
                .toList();
    }

    String gpuRoles(List<LlmDevice> assigned) {
        return String.join(",", roles(assigned).stream().map(role -> role.card() + "=" + role.role()).toList());
    }

    String kv() {
        return settings.get(KV).filter(KV_FORMATS::contains).orElse(DEFAULT_KV);
    }

    String engineSettings(List<LlmDevice> assigned) {
        int gpus = roles(assigned).size();
        return String.join(" ", ENGINE_OPTIONS.stream()
                .filter(option -> !engineValue(option, gpus).isEmpty())
                .map(option -> option.assignment(engineValue(option, gpus)))
                .toList());
    }

    boolean passes(EngineOption option) {
        return !value(option.enabledKey()).equals("false");
    }

    Map<String, Boolean> passedEngineOptions() {
        return ENGINE_OPTIONS.stream().collect(Collectors.toMap(EngineOption::key, this::passes));
    }

    String preset(List<LlmDevice> assigned) {
        String launch = value(MODEL) + "\n" + engineSettings(assigned);
        return "myai-" + HexFormat.of().formatHex(sha256(launch), 0, PRESET_HASH_BYTES);
    }

    private byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private String engineValue(EngineOption option, int gpus) {
        boolean unusableSplit = option.equals(LAYER_SPLIT) && !new LayerSplit(value(LAYER_SPLIT.key())).appliesTo(gpus);
        return unusableSplit || !passes(option) ? "" : value(option.key());
    }

    Validated parse(FormData form, List<LlmDevice> assigned) {
        List<String> errors = new ArrayList<>();
        Settings parsed = settings
                .with(IMAGE, checked(form, IMAGE, IMAGE_FORMAT.asMatchPredicate()::test, "Image must be a Docker image name", errors))
                .with(MODEL, checked(form, MODEL, StrataModel.FORMAT.asMatchPredicate()::test,
                        "Model must be a size or family/size, e.g. qwen/IQ3_S", errors))
                .with(CONTEXT, checked(form, CONTEXT, text -> isBetween(text, 4096, 1_048_576), "Context must be 4096 to 1048576 tokens", errors))
                .with(PARALLEL, checked(form, PARALLEL, text -> isBetween(text, 0, 7), "Parallel requests beside the first must be 0 to 7", errors))
                .with(KV, checked(form, KV, text -> text.isEmpty() || KV_FORMATS.contains(text), "Unknown KV format", errors))
                .with(DATA_PATH, checked(form, DATA_PATH, text -> text.isEmpty() || (text.startsWith("/") && !text.contains("..")),
                        "Data path must be empty or an absolute host path", errors));
        for (EngineOption option : ENGINE_OPTIONS) {
            parsed = parsed.with(option.key(), checked(form, option.key(), option::accepts, option.error(), errors))
                    .with(option.enabledKey(), String.valueOf(form.first(option.enabledKey()).isPresent()));
        }
        for (GpuRole role : new StrataSettings(parsed).roles(assigned)) {
            if (form.first(role.field()).isPresent()) {
                parsed = parsed.with(role.field(), checked(form, role.field(), ROLES::contains, "Unknown GPU role", errors));
            }
        }
        List<GpuRole> roles = new StrataSettings(parsed).roles(assigned);
        if (roles.isEmpty()) {
            errors.add("Strata needs at least one assigned GPU");
        } else if (roles.stream().noneMatch(role -> role.role().equals("main"))) {
            errors.add("One GPU must have the role main");
        }
        StrataSettings parsedSettings = new StrataSettings(parsed);
        String layerSplit = parsedSettings.value(LAYER_SPLIT.key());
        if (parsedSettings.passes(LAYER_SPLIT) && LAYER_SPLIT.accepts(layerSplit) && !new LayerSplit(layerSplit).fits(roles.size())) {
            errors.add("Layer split needs one rising first layer for each GPU after the first");
        }
        String apiKey = form.first(API_KEY).orElse("").strip();
        return new Validated(apiKey.isEmpty() ? parsed : parsed.withSecret(API_KEY, new Secret(apiKey)), errors);
    }

    private String roleOf(LlmDevice gpu, int card) {
        return settings.get(ROLE_PREFIX + gpu.id()).orElse(card == 0 ? "main" : "helper");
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
