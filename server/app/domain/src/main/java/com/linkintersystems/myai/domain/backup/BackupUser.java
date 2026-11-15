package com.linkintersystems.myai.domain.backup;

import com.linkintersystems.myai.domain.user.ApiTokenHash;
import com.linkintersystems.myai.domain.user.PasswordHash;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import java.util.Objects;
import java.util.Optional;

public record BackupUser(UserName name, UserRole role, UserStatus status, Optional<PasswordHash> password,
        Optional<ApiTokenHash> apiToken) {

    public BackupUser {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(apiToken, "apiToken");
    }

    public static BackupUser of(User user, boolean withSecrets) {
        return new BackupUser(user.name(), user.role(), user.status(),
                withSecrets ? Optional.of(user.password()) : Optional.empty(), withSecrets ? user.apiToken() : Optional.empty());
    }

    public Optional<User> asNewUser() {
        return password.map(hash -> new User(name, hash, role, status, apiToken));
    }

    public User appliedTo(User existing) {
        return new User(name, password.orElse(existing.password()), role, status, apiToken.or(existing::apiToken));
    }

    public boolean changesPasswordOf(User existing) {
        return password.filter(hash -> !hash.equals(existing.password())).isPresent();
    }
}
