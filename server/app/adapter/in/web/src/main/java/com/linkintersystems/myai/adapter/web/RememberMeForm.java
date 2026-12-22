package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.user.RememberMeSettings;
import java.time.Duration;
import java.util.Objects;

record RememberMeForm(boolean enabled, String days, boolean renewOnUse) {

    RememberMeForm {
        Objects.requireNonNull(days, "days");
    }

    RememberMeSettings settings() {
        try {
            return new RememberMeSettings(enabled, Duration.ofDays(Long.parseLong(days.strip())), renewOnUse);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Remember me lasts 1 to 365 days", e);
        }
    }
}
