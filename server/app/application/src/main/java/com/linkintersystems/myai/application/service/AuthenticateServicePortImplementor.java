package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.port.in.service.AuthenticateServicePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Objects;

public final class AuthenticateServicePortImplementor implements AuthenticateServicePort {

    private final RouterClients routerClients;
    private final LlmServiceRepositoryPort repository;

    public AuthenticateServicePortImplementor(RouterClients routerClients, LlmServiceRepositoryPort repository) {
        this.routerClients = Objects.requireNonNull(routerClients, "routerClients");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    @Override
    public boolean accepts(String token) {
        return routerClients.serviceOf(Objects.requireNonNull(token, "token")).flatMap(repository::find).isPresent();
    }
}
