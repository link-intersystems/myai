package com.linkintersystems.myai.domain.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.image.ImageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RegistryHostTest {

    @ParameterizedTest
    @ValueSource(strings = {"docker.io", "index.docker.io", "registry-1.docker.io", "hub.docker.com", "https://index.docker.io/v1/",
            " Docker.IO "})
    void mapsEveryDockerHubNameToDockerIo(String name) {
        RegistryHost host = new RegistryHost(name);

        assertThat(host.value()).isEqualTo("docker.io");
        assertThat(host.isDockerHub()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ghcr.io", "https://ghcr.io", "GHCR.io/", "http://ghcr.io/"})
    void keepsOnlyTheLowerCasedHost(String name) {
        assertThat(new RegistryHost(name).value()).isEqualTo("ghcr.io");
    }

    @Test
    void keepsThePort() {
        RegistryHost host = new RegistryHost("registry.example.com:5000");

        assertThat(host.value()).isEqualTo("registry.example.com:5000");
        assertThat(host.isDockerHub()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "ghcr.io/owner", "user@ghcr.io", "ghcr io", "registry.example.com:port", "-ghcr.io"})
    void rejectsWhatIsNotAHost(String name) {
        assertThatThrownBy(() -> new RegistryHost(name)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void takesTheRegistryOfAnImageRepository() {
        assertThat(new RegistryHost(new ImageRepository("index.docker.io", "ollama/ollama"))).isEqualTo(new RegistryHost("docker.io"));
        assertThat(new RegistryHost(new ImageRepository("ghcr.io", "owner/image"))).isEqualTo(new RegistryHost("ghcr.io"));
    }
}
