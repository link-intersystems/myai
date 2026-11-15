package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.in.user.ManageUsersPort;
import com.linkintersystems.myai.port.in.user.UserSummary;
import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import com.linkintersystems.myai.port.out.user.RegistrationSettingsPort;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.List;
import java.util.Objects;

public final class ManageUsersPortImplementor implements ManageUsersPort {

    private final UserRepositoryPort users;
    private final RegistrationSettingsPort settings;
    private final RememberedLoginRepositoryPort rememberedLogins;
    private final InitialPasswordPort initialPassword;

    public ManageUsersPortImplementor(UserRepositoryPort users, RegistrationSettingsPort settings,
            RememberedLoginRepositoryPort rememberedLogins, InitialPasswordPort initialPassword) {
        this.users = Objects.requireNonNull(users, "users");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.rememberedLogins = Objects.requireNonNull(rememberedLogins, "rememberedLogins");
        this.initialPassword = Objects.requireNonNull(initialPassword, "initialPassword");
    }

    @Override
    public List<UserSummary> users() {
        return users.findAll().stream().sorted((a, b) -> a.name().compareTo(b.name()))
                .map(user -> new UserSummary(user.name().value(), user.isAdmin(), user.isActive(), user.apiToken().isPresent(),
                        !user.password().isUnset()))
                .toList();
    }

    @Override
    public RegistrationMode registrationMode() {
        return settings.mode();
    }

    @Override
    public void changeRegistrationMode(RegistrationMode mode) {
        settings.save(Objects.requireNonNull(mode, "mode"));
    }

    @Override
    public synchronized void approve(String name) {
        users.save(existing(name).withStatus(UserStatus.ACTIVE));
    }

    @Override
    public synchronized void setPassword(String name, String password) {
        User user = existing(name);
        Passwords passwords = new Passwords();
        passwords.requireAcceptable(String.valueOf(password));
        users.save(user.withPassword(passwords.hash(password)));
        new PasswordChange(rememberedLogins, initialPassword).ended(user.name());
    }

    @Override
    public synchronized void changeRole(String name, UserRole role, AuthenticatedUser acting) {
        Objects.requireNonNull(role, "role");
        User user = existing(name);
        requireOther(user, acting, "You cannot change your own role");
        users.save(user.withRole(role));
    }

    @Override
    public synchronized void delete(String name, AuthenticatedUser acting) {
        User user = existing(name);
        requireOther(user, acting, "You cannot delete yourself");
        users.delete(user.name());
        rememberedLogins.deleteAllOf(user.name());
    }

    private void requireOther(User user, AuthenticatedUser acting, String refusal) {
        Objects.requireNonNull(acting, "acting");
        if (user.name().value().equals(acting.name())) {
            throw new IllegalArgumentException(refusal);
        }
    }

    private User existing(String name) {
        UserName userName = new UserNames().required(name);
        return users.find(userName).orElseThrow(() -> new IllegalArgumentException("There is no user " + userName));
    }
}
