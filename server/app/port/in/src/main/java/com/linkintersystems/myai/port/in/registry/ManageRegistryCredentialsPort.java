package com.linkintersystems.myai.port.in.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredentialSummary;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import java.util.List;

public interface ManageRegistryCredentialsPort {

    List<RegistryCredentialSummary> credentials();

    SaveRegistryCredentialResult save(String registry, String userName, String secret);

    void remove(RegistryHost registry);
}
