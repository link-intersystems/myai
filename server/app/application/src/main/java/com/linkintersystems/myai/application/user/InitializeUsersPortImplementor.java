package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import com.linkintersystems.myai.port.in.user.InitializeUsersPort;
import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.Objects;
import java.util.Optional;

public final class InitializeUsersPortImplementor implements InitializeUsersPort {

    static final UserName ADMIN = new UserName("admin");

    private final UserRepositoryPort users;
    private final InitialPasswordPort initialPassword;

    public InitializeUsersPortImplementor(UserRepositoryPort users, InitialPasswordPort initialPassword) {
        this.users = Objects.requireNonNull(users, "users");
        this.initialPassword = Objects.requireNonNull(initialPassword, "initialPassword");
    }

    @Override
    public synchronized void initialize() {
        if (!users.findAll().isEmpty()) {
            return;
        }
        Passwords passwords = new Passwords();
        String password = passwords.random();
        users.save(new User(ADMIN, passwords.hash(password), UserRole.ADMIN, UserStatus.ACTIVE, Optional.empty()));
        initialPassword.publish(password);
    }
}
