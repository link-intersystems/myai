package com.linkintersystems.myai.port.in.user;

import java.util.Optional;

public interface AuthenticateUserPort {

    Optional<AuthenticatedUser> login(String name, String password);

    Optional<AuthenticatedUser> byApiToken(String token);

    Optional<AuthenticatedUser> current(String name);
}
