package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class RegistryLoginPortMock implements RegistryLoginPort {

    private final Map<RegistryHost, RegistryLoginResult> results = new HashMap<>();
    private final List<RegistryCredential> attempts = new ArrayList<>();

    @Override
    public RegistryLoginResult login(RegistryCredential credential) {
        Objects.requireNonNull(credential, "credential");
        attempts.add(credential);
        return results.getOrDefault(credential.registry(), new RegistryLoginResult.Accepted());
    }

    public void answer(RegistryHost registry, RegistryLoginResult result) {
        results.put(Objects.requireNonNull(registry, "registry"), Objects.requireNonNull(result, "result"));
    }

    public List<RegistryCredential> attempts() {
        return List.copyOf(attempts);
    }
}
