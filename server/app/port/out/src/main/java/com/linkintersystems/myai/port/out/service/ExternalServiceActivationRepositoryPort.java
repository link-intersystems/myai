package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.InactiveExternalServices;

public interface ExternalServiceActivationRepositoryPort {

    InactiveExternalServices load();

    void save(InactiveExternalServices inactive);
}
