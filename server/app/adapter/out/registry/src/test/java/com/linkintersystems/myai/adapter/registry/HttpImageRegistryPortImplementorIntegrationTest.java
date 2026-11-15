package com.linkintersystems.myai.adapter.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.port.out.registry.RegistryRateLimitedException;
import com.linkintersystems.myai.port.out.registry.RegistryRejectedException;
import com.linkintersystems.myai.port.out.registry.RegistryTimeoutException;
import com.linkintersystems.myai.port.out.registry.RegistryUnreachableException;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HttpImageRegistryPortImplementorIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-11-15T10:00:00Z");
    private static final ImageRepository TEAM_APP = new ImageRepository("registry.test", "team/app");

    private final StubRegistry registry = new StubRegistry();
    private final HttpImageRegistryPortImplementor port = portOn(registry.address());

    HttpImageRegistryPortImplementorIntegrationTest() throws IOException {
    }

    @AfterEach
    void stopRegistry() throws IOException {
        registry.close();
    }

    @Test
    void listsTheTagsOfAllPagesWithAnAnonymousToken() {
        assertThat(port.tags(TEAM_APP)).extracting(RegistryTag::name).containsExactly("1.0", "1.1", "main");
        assertThat(port.tags(TEAM_APP)).allSatisfy(tag -> assertThat(tag.published()).isEmpty());
        assertThat(registry.requests()).contains("GET /token?service=stub&scope=repository%3Ateam%2Fapp%3Apull");
    }

    @Test
    void listsDockerHubTagsWithTheirPushDateThroughTheHubApi() {
        assertThat(port.tags(new ImageRepository("docker.io", "ollama/ollama"))).containsExactly(
                new RegistryTag("0.13.1-rocm", Optional.of(Instant.parse("2026-11-10T08:15:30.123456Z"))),
                new RegistryTag("0.12.3-rocm", Optional.empty()));
    }

    @Test
    void readsTheDigestOfATagFromTheManifestHead() {
        assertThat(port.digest(TEAM_APP, "main")).isEqualTo(new ImageDigest("sha256:abc123"));
        assertThat(registry.requests()).contains("HEAD /v2/team/app/manifests/main");
    }

    @Test
    void reportsARateLimitWithTheTimeToRetryAt() {
        assertThatThrownBy(() -> port.tags(new ImageRepository("registry.test", "rate/limited")))
                .isInstanceOfSatisfying(RegistryRateLimitedException.class,
                        limited -> assertThat(limited.retryAt()).contains(NOW.plusSeconds(120)));
    }

    @Test
    void reportsAnUnknownRepositoryAsRejected() {
        assertThatThrownBy(() -> port.tags(new ImageRepository("registry.test", "no/such")))
                .isInstanceOfSatisfying(RegistryRejectedException.class, rejected -> assertThat(rejected.status()).isEqualTo(404));
    }

    @Test
    void reportsASlowRegistryAsTimeout() {
        HttpImageRegistryPortImplementor impatient = new HttpImageRegistryPortImplementor(new StubAddresses(registry.address()),
                Duration.ofMillis(300), Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> impatient.tags(new ImageRepository("registry.test", "slow/app"))).isInstanceOf(RegistryTimeoutException.class);
    }

    @Test
    void reportsARegistryThatDoesNotListenAsUnreachable() throws IOException {
        URI closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = URI.create("http://localhost:" + socket.getLocalPort());
        }

        assertThatThrownBy(() -> portOn(closed).tags(TEAM_APP)).isInstanceOf(RegistryUnreachableException.class);
    }

    private HttpImageRegistryPortImplementor portOn(URI address) {
        return new HttpImageRegistryPortImplementor(new StubAddresses(address), Duration.ofSeconds(5), Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
