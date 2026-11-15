package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import com.linkintersystems.myai.port.out.registry.RegistryLoginPort;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;

public final class HttpRegistryLoginPortImplementor implements RegistryLoginPort {

    private final RegistryAddresses addresses;
    private final Duration timeout;
    private final ObjectMapper json = new ObjectMapper();

    public HttpRegistryLoginPortImplementor(RegistryAddresses addresses, Duration timeout) {
        this.addresses = Objects.requireNonNull(addresses, "addresses");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    @Override
    public RegistryLoginResult login(RegistryCredential credential) {
        Objects.requireNonNull(credential, "credential");
        try (HttpClient client = newClient()) {
            LoginRequests requests = new LoginRequests(client, timeout);
            RegistryLoginResult registry = new OciRegistryLogin(requests, json).login(addresses.registryApi(credential.registry()), credential);
            if (!(registry instanceof RegistryLoginResult.Accepted)) {
                return registry;
            }
            return addresses.dockerHubApi(credential.registry()).map(hubApi -> new DockerHubLogin(requests, json).login(hubApi, credential))
                    .orElse(registry);
        } catch (LoginUnreachableException e) {
            return new RegistryLoginResult.Unreachable(e.getMessage());
        }
    }

    private HttpClient newClient() {
        return HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NORMAL)
                .proxy(ProxySelector.getDefault()).build();
    }
}
