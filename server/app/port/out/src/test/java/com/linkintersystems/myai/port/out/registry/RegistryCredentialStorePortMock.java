package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredentials;
import java.util.Objects;

public class RegistryCredentialStorePortMock implements RegistryCredentialStorePort {

    private RegistryCredentials credentials = RegistryCredentials.NONE;

    @Override
    public RegistryCredentials load() {
        return credentials;
    }

    @Override
    public void save(RegistryCredentials credentials) {
        this.credentials = Objects.requireNonNull(credentials, "credentials");
    }
}
