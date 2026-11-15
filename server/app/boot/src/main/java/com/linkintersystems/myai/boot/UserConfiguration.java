package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.FileInitialPasswordPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonRegistrationSettingsPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonRememberMeSettingsPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonRememberedLoginRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonRouterAccessSettingsPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonUserRepositoryPortImplementor;
import com.linkintersystems.myai.application.user.AuthenticateUserPortImplementor;
import com.linkintersystems.myai.application.user.InitializeUsersPortImplementor;
import com.linkintersystems.myai.application.user.ManageAccountPortImplementor;
import com.linkintersystems.myai.application.user.ManageUsersPortImplementor;
import com.linkintersystems.myai.application.user.RegisterUserPortImplementor;
import com.linkintersystems.myai.application.user.RememberMePortImplementor;
import com.linkintersystems.myai.application.user.RouterAccessPortImplementor;
import com.linkintersystems.myai.port.in.user.AuthenticateUserPort;
import com.linkintersystems.myai.port.in.user.InitializeUsersPort;
import com.linkintersystems.myai.port.in.user.ManageAccountPort;
import com.linkintersystems.myai.port.in.user.ManageUsersPort;
import com.linkintersystems.myai.port.in.user.RegisterUserPort;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import com.linkintersystems.myai.port.in.user.RouterAccessPort;
import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import com.linkintersystems.myai.port.out.user.RegistrationSettingsPort;
import com.linkintersystems.myai.port.out.user.RememberMeSettingsPort;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import com.linkintersystems.myai.port.out.user.RouterAccessSettingsPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class UserConfiguration {

    @Bean
    UserRepositoryPort userRepositoryPort(ServiceProperties properties) {
        return new JsonUserRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    RegistrationSettingsPort registrationSettingsPort(ServiceProperties properties) {
        return new JsonRegistrationSettingsPortImplementor(properties.dataDir());
    }

    @Bean
    InitialPasswordPort initialPasswordPort(ServiceProperties properties) {
        return new FileInitialPasswordPortImplementor(properties.dataDir());
    }

    @Bean
    RouterAccessSettingsPort routerAccessSettingsPort(ServiceProperties properties) {
        return new JsonRouterAccessSettingsPortImplementor(properties.dataDir());
    }

    @Bean
    RouterAccessPort routerAccessPort(RouterAccessSettingsPort settings) {
        return new RouterAccessPortImplementor(settings);
    }

    @Bean
    RememberedLoginRepositoryPort rememberedLoginRepositoryPort(ServiceProperties properties) {
        return new JsonRememberedLoginRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    RememberMeSettingsPort rememberMeSettingsPort(ServiceProperties properties) {
        return new JsonRememberMeSettingsPortImplementor(properties.dataDir());
    }

    @Bean
    RememberMePort rememberMePort(RememberedLoginRepositoryPort logins, RememberMeSettingsPort settings, UserRepositoryPort users) {
        return new RememberMePortImplementor(logins, settings, users, Clock.systemUTC());
    }

    @Bean
    InitializeUsersPort initializeUsersPort(UserRepositoryPort users, InitialPasswordPort initialPassword) {
        return new InitializeUsersPortImplementor(users, initialPassword);
    }

    @Bean
    UsersInitializer usersInitializer(InitializeUsersPort users) {
        return new UsersInitializer(users);
    }

    @Bean
    AuthenticateUserPort authenticateUserPort(UserRepositoryPort users) {
        return new AuthenticateUserPortImplementor(users);
    }

    @Bean
    RegisterUserPort registerUserPort(UserRepositoryPort users, RegistrationSettingsPort settings) {
        return new RegisterUserPortImplementor(users, settings);
    }

    @Bean
    ManageUsersPort manageUsersPort(UserRepositoryPort users, RegistrationSettingsPort settings,
            RememberedLoginRepositoryPort rememberedLogins, InitialPasswordPort initialPassword) {
        return new ManageUsersPortImplementor(users, settings, rememberedLogins, initialPassword);
    }

    @Bean
    ManageAccountPort manageAccountPort(UserRepositoryPort users, InitialPasswordPort initialPassword,
            RememberedLoginRepositoryPort rememberedLogins) {
        return new ManageAccountPortImplementor(users, initialPassword, rememberedLogins);
    }
}
