package com.linkintersystems.myai.adapter.registry;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.adapter.registry.StubLoginRegistry.Kind;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.testing.httpstub.StubRequest;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class HttpRegistryLoginPortImplementorIntegrationTest {

    private static final Instant SAVED = Instant.parse("2026-11-15T10:00:00Z");

    @Test
    void acceptsALoginWithAnUnscopedTokenFromTheBearerChallenge() throws IOException {
        try (StubLoginRegistry registry = new StubLoginRegistry(Kind.BEARER)) {
            assertThat(portOn(registry.address()).login(credential("registry.test", StubLoginRegistry.SECRET)))
                    .isEqualTo(new RegistryLoginResult.Accepted());
            assertThat(registry.requests()).extracting(StubRequest::toString).contains("GET /token?service=stub");
        }
    }

    @Test
    void rejectsALoginTheTokenEndpointRefuses() throws IOException {
        try (StubLoginRegistry registry = new StubLoginRegistry(Kind.BEARER)) {
            RegistryLoginResult result = portOn(registry.address()).login(credential("registry.test", "wrong"));

            assertThat(result).isInstanceOf(RegistryLoginResult.Rejected.class);
            assertThat(result.toString()).doesNotContain("wrong");
        }
    }

    @Test
    void logsInWithBasicWhenTheRegistryAsksForIt() throws IOException {
        try (StubLoginRegistry registry = new StubLoginRegistry(Kind.BASIC)) {
            assertThat(portOn(registry.address()).login(credential("registry.test", StubLoginRegistry.SECRET)))
                    .isEqualTo(new RegistryLoginResult.Accepted());
            assertThat(portOn(registry.address()).login(credential("registry.test", "wrong")))
                    .isInstanceOf(RegistryLoginResult.Rejected.class);
        }
    }

    @Test
    void acceptsAnyLoginOnAnOpenRegistry() throws IOException {
        try (StubLoginRegistry registry = new StubLoginRegistry(Kind.OPEN)) {
            assertThat(portOn(registry.address()).login(credential("registry.test", "anything")))
                    .isEqualTo(new RegistryLoginResult.Accepted());
        }
    }

    @Test
    void reportsAnUnexpectedAnswerAsUnreachable() throws IOException {
        try (StubLoginRegistry registry = new StubLoginRegistry(Kind.BROKEN)) {
            assertThat(portOn(registry.address()).login(credential("registry.test", StubLoginRegistry.SECRET)))
                    .isInstanceOfSatisfying(RegistryLoginResult.Unreachable.class,
                            unreachable -> assertThat(unreachable.reason()).startsWith("status 500"));
        }
    }

    @Test
    void logsInToTheDockerHubApiToo() throws IOException {
        try (StubLoginRegistry registry = new StubLoginRegistry(Kind.BEARER)) {
            assertThat(portOn(registry.address()).login(credential("docker.io", StubLoginRegistry.SECRET)))
                    .isEqualTo(new RegistryLoginResult.Accepted());
            assertThat(registry.requests()).extracting(StubRequest::toString).contains("POST /v2/auth/token");
        }
    }

    @Test
    void reportsARegistryThatIsNotThereAsUnreachable() throws IOException {
        URI nowhere;
        try (ServerSocket socket = new ServerSocket(0)) {
            nowhere = URI.create("http://localhost:" + socket.getLocalPort());
        }

        assertThat(portOn(nowhere).login(credential("registry.test", StubLoginRegistry.SECRET)))
                .isInstanceOf(RegistryLoginResult.Unreachable.class);
    }

    private HttpRegistryLoginPortImplementor portOn(URI address) {
        return new HttpRegistryLoginPortImplementor(new StubAddresses(address), Duration.ofSeconds(2));
    }

    private RegistryCredential credential(String registry, String secret) {
        return new RegistryCredential(new RegistryHost(registry), StubLoginRegistry.USER, new Secret(secret), SAVED);
    }
}
