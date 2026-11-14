package com.linkintersystems.myai.domain.user;

import java.util.Objects;
import java.util.Optional;

public record User(UserName name, PasswordHash password, UserRole role, UserStatus status, Optional<ApiTokenHash> apiToken) {

    public User {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(apiToken, "apiToken");
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public User withPassword(PasswordHash changed) {
        return new User(name, changed, role, status, apiToken);
    }

    public User withRole(UserRole changed) {
        return new User(name, password, changed, status, apiToken);
    }

    public User withStatus(UserStatus changed) {
        return new User(name, password, role, changed, apiToken);
    }

    public User withApiToken(ApiTokenHash changed) {
        return new User(name, password, role, status, Optional.of(changed));
    }
}
