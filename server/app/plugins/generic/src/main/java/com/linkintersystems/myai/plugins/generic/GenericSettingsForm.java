package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class GenericSettingsForm {

    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");
    private static final Set<String> API_NAMES = Set.of(ApiFlavor.values()).stream()
            .map(api -> api.name().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());

    private final Settings stored;

    GenericSettingsForm(Settings stored) {
        this.stored = Objects.requireNonNull(stored, "stored");
    }

    Validated parse(FormData form) {
        List<String> errors = new ArrayList<>();
        String image = field(form, GenericSettings.IMAGE).strip();
        if (!IMAGE_FORMAT.matcher(image).matches()) {
            errors.add("Image must be a Docker image name");
        }
        String port = field(form, GenericSettings.PORT).strip();
        if (new PortText(port).port().isEmpty()) {
            errors.add("Port must be a number from 1 to 65535");
        }
        Map<String, String> environment = new EnvironmentVariables(field(form, GenericSettings.ENVIRONMENT)).parse(errors);
        new Volumes(field(form, GenericSettings.VOLUMES)).parse(errors);
        new WebInterfaceLines(field(form, GenericSettings.WEB_INTERFACES)).parse(errors);
        Settings parsed = new SecretEnvironment(stored).parse(field(form, GenericSettings.SECRET_ENVIRONMENT), stored, errors);
        new SecretEnvironment(parsed).names().stream().filter(environment::containsKey).forEach(name ->
                errors.add(name + " is both a plain and a secret environment variable"));
        return new Validated(parsed
                .with(GenericSettings.IMAGE, image)
                .with(GenericSettings.ENTRYPOINT, field(form, GenericSettings.ENTRYPOINT))
                .with(GenericSettings.COMMAND, field(form, GenericSettings.COMMAND))
                .with(GenericSettings.ENVIRONMENT, field(form, GenericSettings.ENVIRONMENT))
                .with(GenericSettings.VOLUMES, field(form, GenericSettings.VOLUMES))
                .with(GenericSettings.PORT, port)
                .with(GenericSettings.APIS, apis(form))
                .with(GenericSettings.WEB_INTERFACES, field(form, GenericSettings.WEB_INTERFACES)), errors);
    }

    private String apis(FormData form) {
        return form.all(GenericSettings.APIS).stream().filter(API_NAMES::contains).distinct().sorted()
                .collect(Collectors.joining(","));
    }

    private String field(FormData form, String name) {
        return form.first(name).orElse("");
    }

    record Validated(Settings settings, List<String> errors) {

        boolean isValid() {
            return errors.isEmpty();
        }
    }
}
