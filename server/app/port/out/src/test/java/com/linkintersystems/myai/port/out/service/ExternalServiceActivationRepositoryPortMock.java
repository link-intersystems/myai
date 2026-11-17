package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import java.util.Objects;

public class ExternalServiceActivationRepositoryPortMock implements ExternalServiceActivationRepositoryPort {

    private InactiveExternalServices inactive = InactiveExternalServices.NONE;

    @Override
    public synchronized InactiveExternalServices load() {
        return inactive;
    }

    @Override
    public synchronized void save(InactiveExternalServices inactive) {
        this.inactive = Objects.requireNonNull(inactive, "inactive");
    }
}
