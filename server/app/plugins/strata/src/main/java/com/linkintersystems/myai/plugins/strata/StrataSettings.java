package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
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
    static final String WEB_INTERFACE = "web-interface";
    static final String ROLE_PREFIX = "role-";
    static final List<String> ROLES = List.of("main", "helper");

    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");

    private final Settings settings;

    StrataSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String value(String key) {
        return settings.get(key).orElse("");
    }

    CatalogModel model() {
        return new StrataCatalog().find(value(MODEL)).orElse(new StrataCatalog().models().getFirst());
    }

    int requestsAtOnce() {
        return Integer.parseInt(value(PARALLEL)) + 1;
    }

    Optional<String> dataPath() {
        return settings.get(DATA_PATH).filter(path -> !path.isBlank());
    }

    boolean webInterface() {
        return Boolean.parseBoolean(value(WEB_INTERFACE));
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

    Validated parse(FormData form, List<LlmDevice> assigned) {
        List<String> errors = new ArrayList<>();
        Settings parsed = settings
                .with(IMAGE, checked(form, IMAGE, IMAGE_FORMAT.asMatchPredicate()::test, "Image must be a Docker image name", errors))
                .with(MODEL, checked(form, MODEL, key -> new StrataCatalog().find(key).isPresent(), "Choose a model of the catalog", errors))
                .with(CONTEXT, checked(form, CONTEXT, text -> isBetween(text, 4096, 1_048_576), "Context must be 4096 to 1048576 tokens", errors))
                .with(PARALLEL, checked(form, PARALLEL, text -> isBetween(text, 0, 7), "Parallel requests beside the first must be 0 to 7", errors))
                .with(DATA_PATH, checked(form, DATA_PATH, text -> text.isEmpty() || (text.startsWith("/") && !text.contains("..")),
                        "Data path must be empty or an absolute host path", errors))
                .with(WEB_INTERFACE, String.valueOf(form.first(WEB_INTERFACE).isPresent()));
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
