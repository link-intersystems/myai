package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.ApiTokenHash;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.in.user.AuthenticateUserPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.Objects;
import java.util.Optional;

public final class AuthenticateUserPortImplementor implements AuthenticateUserPort {

    private final UserRepositoryPort users;

    public AuthenticateUserPortImplementor(UserRepositoryPort users) {
        this.users = Objects.requireNonNull(users, "users");
    }

    @Override
    public Optional<AuthenticatedUser> login(String name, String password) {
        Objects.requireNonNull(password, "password");
        Passwords passwords = new Passwords();
        Optional<User> user = new UserNames().parsed(name).flatMap(users::find);
        if (user.isEmpty()) {
            passwords.spendTimeOfAMismatch(password);
            return Optional.empty();
        }
        return user.filter(found -> passwords.matches(password, found.password()))
                .filter(User::isActive)
                .map(this::authenticated);
    }

    @Override
    public Optional<AuthenticatedUser> byApiToken(String token) {
        Objects.requireNonNull(token, "token");
        ApiTokens tokens = new ApiTokens();
        ApiTokenHash presented = tokens.hash(token);
        return users.findAll().stream()
                .filter(User::isActive)
                .filter(user -> user.apiToken().filter(stored -> tokens.matches(stored, presented)).isPresent())
                .findFirst()
                .map(this::authenticated);
    }

    @Override
    public Optional<AuthenticatedUser> current(String name) {
        return new UserNames().parsed(name).flatMap(users::find).filter(User::isActive).map(this::authenticated);
    }

    private AuthenticatedUser authenticated(User user) {
        return new AuthenticatedUser(user.name().value(), user.isAdmin());
    }
}
