package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.user.RegistrationMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.util.MultiValueMap;

final class UserSettingsForm {

    private final MultiValueMap<String, String> fields;

    UserSettingsForm(MultiValueMap<String, String> fields) {
        this.fields = Objects.requireNonNull(fields, "fields");
    }

    RegistrationMode mode() {
        try {
            return RegistrationMode.valueOf(text("mode"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown registration mode: " + text("mode"), e);
        }
    }

    RememberMeForm rememberMeForm() {
        return new RememberMeForm(checked("rememberMe"), text("rememberDays"), checked("renewOnUse"));
    }

    boolean framed() {
        return checked("framed");
    }

    boolean bound() {
        return checked("bound");
    }

    List<String> modelManagers() {
        return Optional.ofNullable(fields.get("modelManager")).map(List::copyOf).orElse(List.of());
    }

    ContainerFilesForm containerFilesForm() {
        return new ContainerFilesForm(checked("containerFiles"), text("budgetSeconds"), text("budgetMegabytes"),
                text("previewKilobytes"), text("maxEntries"));
    }

    boolean anonymous() {
        return checked("anonymous");
    }

    private boolean checked(String name) {
        return "true".equals(fields.getFirst(name));
    }

    private String text(String name) {
        return Optional.ofNullable(fields.getFirst(name)).orElse("");
    }
}
