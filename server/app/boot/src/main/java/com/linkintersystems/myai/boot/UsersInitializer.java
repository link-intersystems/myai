package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.port.in.user.InitializeUsersPort;
import java.util.Objects;
import org.springframework.beans.factory.SmartInitializingSingleton;

final class UsersInitializer implements SmartInitializingSingleton {

    private final InitializeUsersPort users;

    UsersInitializer(InitializeUsersPort users) {
        this.users = Objects.requireNonNull(users, "users");
    }

    @Override
    public void afterSingletonsInstantiated() {
        users.initialize();
    }
}
