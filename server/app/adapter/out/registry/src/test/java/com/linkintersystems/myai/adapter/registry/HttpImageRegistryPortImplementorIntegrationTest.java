package com.linkintersystems.myai.adapter.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.port.out.registry.RegistryLoginRejectedException;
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
    private static final ImageRepository TEAM_PRIVATE = new ImageRepository("registry.test", "team/private");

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
        assertThat(port.tags(TEAM_APP, Optional.empty())).extracting(RegistryTag::name).containsExactly("1.0", "1.1", "main");
        assertThat(port.tags(TEAM_APP, Optional.empty())).allSatisfy(tag -> assertThat(tag.published()).isEmpty());
        assertThat(registry.requests()).contains("GET /token?service=stub&scope=repository%3Ateam%2Fapp%3Apull");
    }

    @Test
    void listsDockerHubTagsWithTheirPushDateThroughTheHubApi() {
        assertThat(port.tags(new ImageRepository("docker.io", "ollama/ollama"), Optional.empty())).containsExactly(
                new RegistryTag("0.13.1-rocm", Optional.of(Instant.parse("2026-11-10T08:15:30.123456Z"))),
                new RegistryTag("0.12.3-rocm", Optional.empty()));
    }

    @Test
    void readsTheDigestOfATagFromTheManifestHead() {
        assertThat(port.digest(TEAM_APP, "main", Optional.empty())).isEqualTo(new ImageDigest("sha256:abc123"));
        assertThat(registry.requests()).contains("HEAD /v2/team/app/manifests/main");
    }

    @Test
    void listsPrivateTagsWithATokenFetchedWithTheCredential() {
        assertThat(port.tags(TEAM_PRIVATE, credential(StubRegistry.SECRET))).extracting(RegistryTag::name).containsExactly("secret-1");
    }

    @Test
    void reportsACredentialTheTokenEndpointRejects() {
        assertThatThrownBy(() -> port.tags(TEAM_PRIVATE, credential("wrong")))
                .isInstanceOfSatisfying(RegistryLoginRejectedException.class, rejected -> {
                    assertThat(rejected.registry()).isEqualTo(new RegistryHost("registry.test"));
                    assertThat(rejected.getMessage()).doesNotContain("wrong");
                });
    }

    @Test
    void reportsAPrivateRepositoryWithoutCredentialAsRejectedNotAsALoginFailure() {
        assertThatThrownBy(() -> port.tags(TEAM_PRIVATE, Optional.empty()))
                .isInstanceOfSatisfying(RegistryRejectedException.class, rejected -> assertThat(rejected.status()).isEqualTo(401));
    }

    @Test
    void sendsTheCredentialAsBasicWhenTheRegistryAsksForIt() {
        ImageRepository basic = new ImageRepository("registry.test", "basic/app");

        assertThat(port.tags(basic, credential(StubRegistry.SECRET))).extracting(RegistryTag::name).containsExactly("basic-1");
        assertThatThrownBy(() -> port.tags(basic, credential("wrong"))).isInstanceOf(RegistryLoginRejectedException.class);
    }

    @Test
    void listsPrivateDockerHubTagsWithAHubApiToken() {
        ImageRepository hubPrivate = new ImageRepository("docker.io", "team/private");

        assertThat(port.tags(hubPrivate, credential(StubRegistry.SECRET))).extracting(RegistryTag::name).containsExactly("hub-secret-1");
        assertThatThrownBy(() -> port.tags(hubPrivate, credential("wrong"))).isInstanceOf(RegistryLoginRejectedException.class);
        assertThatThrownBy(() -> port.tags(hubPrivate, Optional.empty()))
                .isInstanceOfSatisfying(RegistryRejectedException.class, rejected -> assertThat(rejected.status()).isEqualTo(403));
    }

    @Test
    void reportsARateLimitWithTheTimeToRetryAt() {
        assertThatThrownBy(() -> port.tags(new ImageRepository("registry.test", "rate/limited"), Optional.empty()))
                .isInstanceOfSatisfying(RegistryRateLimitedException.class,
                        limited -> assertThat(limited.retryAt()).contains(NOW.plusSeconds(120)));
    }

    @Test
    void reportsAnUnknownRepositoryAsRejected() {
        assertThatThrownBy(() -> port.tags(new ImageRepository("registry.test", "no/such"), Optional.empty()))
                .isInstanceOfSatisfying(RegistryRejectedException.class, rejected -> assertThat(rejected.status()).isEqualTo(404));
    }

    @Test
    void reportsASlowRegistryAsTimeout() {
        HttpImageRegistryPortImplementor impatient = new HttpImageRegistryPortImplementor(new StubAddresses(registry.address()),
                Duration.ofMillis(300), Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> impatient.tags(new ImageRepository("registry.test", "slow/app"), Optional.empty())).isInstanceOf(RegistryTimeoutException.class);
    }

    @Test
    void reportsARegistryThatDoesNotListenAsUnreachable() throws IOException {
        URI closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = URI.create("http://localhost:" + socket.getLocalPort());
        }

        assertThatThrownBy(() -> portOn(closed).tags(TEAM_APP, Optional.empty())).isInstanceOf(RegistryUnreachableException.class);
    }

    private HttpImageRegistryPortImplementor portOn(URI address) {
        return new HttpImageRegistryPortImplementor(new StubAddresses(address), Duration.ofSeconds(5), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Optional<RegistryCredential> credential(String secret) {
        return Optional.of(new RegistryCredential(new RegistryHost("registry.test"), StubRegistry.USER, new Secret(secret), NOW));
    }
}
