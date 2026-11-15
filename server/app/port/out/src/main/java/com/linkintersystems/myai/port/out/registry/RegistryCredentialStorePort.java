package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredentials;

public interface RegistryCredentialStorePort {

    RegistryCredentials load();

    void save(RegistryCredentials credentials);
}
