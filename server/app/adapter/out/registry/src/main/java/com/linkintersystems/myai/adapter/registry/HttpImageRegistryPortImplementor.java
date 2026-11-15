package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPort;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

public final class HttpImageRegistryPortImplementor implements ImageRegistryPort {

    private final RegistryAddresses addresses;
    private final Duration timeout;
    private final Clock clock;
    private final ObjectMapper json = new ObjectMapper();

    public HttpImageRegistryPortImplementor(RegistryAddresses addresses, Duration timeout, Clock clock) {
        this.addresses = Objects.requireNonNull(addresses, "addresses");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public List<RegistryTag> tags(ImageRepository repository) {
        Objects.requireNonNull(repository, "repository");
        try (HttpClient client = newClient()) {
            RegistryRequests requests = requests(client);
            return addresses.dockerHubApi(repository)
                    .map(hubApi -> new DockerHubTagListing(requests).tags(hubApi, repository))
                    .orElseGet(() -> new OciTagListing(requests).tags(addresses.registryApi(repository), repository));
        }
    }

    @Override
    public ImageDigest digest(ImageRepository repository, String tag) {
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(tag, "tag");
        try (HttpClient client = newClient()) {
            return new OciDigestLookup(requests(client)).digest(addresses.registryApi(repository), repository, tag);
        }
    }

    private RegistryRequests requests(HttpClient client) {
        return new RegistryRequests(client, timeout, clock, json);
    }

    private HttpClient newClient() {
        return HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NORMAL)
                .proxy(ProxySelector.getDefault()).build();
    }
}
