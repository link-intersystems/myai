package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.dockerjava.api.model.AuthConfig;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.secret.Secret;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PullAuthenticationTest {

    @Test
    void namesTheBareRegistryHostSoTheDaemonSendsTheCredentialThere() {
        AuthConfig config = new PullAuthentication(credential("ghcr.io")).authConfig();

        assertThat(config.getRegistryAddress()).isEqualTo("ghcr.io");
        assertThat(config.getUsername()).isEqualTo("octocat");
        assertThat(config.getPassword()).isEqualTo("s3cret");
    }

    @Test
    void namesDockerHubByItsIndexAddress() {
        assertThat(new PullAuthentication(credential("registry-1.docker.io")).authConfig().getRegistryAddress())
                .isEqualTo("https://index.docker.io/v1/");
    }

    @Test
    void keepsThePortOfAPrivateRegistry() {
        assertThat(new PullAuthentication(credential("registry.example.com:5000")).registryAddress()).isEqualTo("registry.example.com:5000");
    }

    private RegistryCredential credential(String registry) {
        return new RegistryCredential(new RegistryHost(registry), "octocat", new Secret("s3cret"), Instant.parse("2026-11-15T10:00:00Z"));
    }
}
