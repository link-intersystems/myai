package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import java.util.Objects;

public final class PasswordChange {

    private final RememberedLoginRepositoryPort rememberedLogins;
    private final InitialPasswordPort initialPassword;

    public PasswordChange(RememberedLoginRepositoryPort rememberedLogins, InitialPasswordPort initialPassword) {
        this.rememberedLogins = Objects.requireNonNull(rememberedLogins, "rememberedLogins");
        this.initialPassword = Objects.requireNonNull(initialPassword, "initialPassword");
    }

    public void ended(UserName user) {
        Objects.requireNonNull(user, "user");
        rememberedLogins.deleteAllOf(user);
        if (user.equals(InitializeUsersPortImplementor.ADMIN)) {
            initialPassword.withdraw();
        }
    }
}
