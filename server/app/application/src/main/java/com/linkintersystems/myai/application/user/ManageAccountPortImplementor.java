package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.in.user.ManageAccountPort;
import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.Objects;

public final class ManageAccountPortImplementor implements ManageAccountPort {

    private final UserRepositoryPort users;
    private final InitialPasswordPort initialPassword;
    private final RememberedLoginRepositoryPort rememberedLogins;

    public ManageAccountPortImplementor(UserRepositoryPort users, InitialPasswordPort initialPassword,
            RememberedLoginRepositoryPort rememberedLogins) {
        this.users = Objects.requireNonNull(users, "users");
        this.initialPassword = Objects.requireNonNull(initialPassword, "initialPassword");
        this.rememberedLogins = Objects.requireNonNull(rememberedLogins, "rememberedLogins");
    }

    @Override
    public boolean hasApiToken(String name) {
        return existing(name).apiToken().isPresent();
    }

    @Override
    public synchronized void changePassword(String name, String current, String changed) {
        User user = existing(name);
        Passwords passwords = new Passwords();
        if (!passwords.matches(String.valueOf(current), user.password())) {
            throw new IllegalArgumentException("The current password is wrong");
        }
        passwords.requireAcceptable(String.valueOf(changed));
        users.save(user.withPassword(passwords.hash(changed)));
        rememberedLogins.deleteAllOf(user.name());
        if (user.name().equals(InitializeUsersPortImplementor.ADMIN)) {
            initialPassword.withdraw();
        }
    }

    @Override
    public synchronized String renewApiToken(String name) {
        User user = existing(name);
        ApiTokens tokens = new ApiTokens();
        String token = tokens.generate();
        users.save(user.withApiToken(tokens.hash(token)));
        return token;
    }

    private User existing(String name) {
        UserName userName = new UserNames().required(name);
        return users.find(userName).orElseThrow(() -> new IllegalArgumentException("There is no user " + userName));
    }
}
