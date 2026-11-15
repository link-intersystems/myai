package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import com.linkintersystems.myai.port.in.user.RegisterUserPort;
import com.linkintersystems.myai.port.in.user.RegistrationOutcome;
import com.linkintersystems.myai.port.out.user.RegistrationSettingsPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.Objects;
import java.util.Optional;

public final class RegisterUserPortImplementor implements RegisterUserPort {

    private final UserRepositoryPort users;
    private final RegistrationSettingsPort settings;

    public RegisterUserPortImplementor(UserRepositoryPort users, RegistrationSettingsPort settings) {
        this.users = Objects.requireNonNull(users, "users");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public boolean isOpen() {
        return settings.mode() != RegistrationMode.DISABLED;
    }

    @Override
    public synchronized RegistrationOutcome register(String name, String password) {
        RegistrationMode mode = settings.mode();
        if (mode == RegistrationMode.DISABLED) {
            return new RegistrationOutcome.Rejected("Registration is closed");
        }
        Optional<UserName> userName = new UserNames().parsed(name);
        if (userName.isEmpty()) {
            return new RegistrationOutcome.Rejected("A user name is 1 to 32 lowercase letters, digits, '.', '_' or '-'");
        }
        if (users.find(userName.get()).isPresent()) {
            return new RegistrationOutcome.Rejected("The user name is taken");
        }
        Passwords passwords = new Passwords();
        try {
            passwords.requireAcceptable(String.valueOf(password));
        } catch (IllegalArgumentException e) {
            return new RegistrationOutcome.Rejected(e.getMessage());
        }
        boolean approved = mode == RegistrationMode.AUTOMATIC_APPROVAL;
        users.save(new User(userName.get(), passwords.hash(password), UserRole.USER,
                approved ? UserStatus.ACTIVE : UserStatus.PENDING, Optional.empty()));
        return approved ? new RegistrationOutcome.Active() : new RegistrationOutcome.AwaitingApproval();
    }
}
