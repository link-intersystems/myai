package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.UserName;
import java.util.Locale;
import java.util.Optional;

final class UserNames {

    Optional<UserName> parsed(String name) {
        try {
            return Optional.of(new UserName(String.valueOf(name).strip().toLowerCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    UserName required(String name) {
        return parsed(name).orElseThrow(() -> new IllegalArgumentException("Invalid user name " + name));
    }
}
