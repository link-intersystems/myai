package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;

public interface RegistryLoginPort {

    RegistryLoginResult login(RegistryCredential credential);
}
