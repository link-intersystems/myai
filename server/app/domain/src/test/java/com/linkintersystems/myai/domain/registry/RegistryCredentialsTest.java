package com.linkintersystems.myai.domain.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.secret.Secret;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegistryCredentialsTest {

    private final RegistryCredential ghcr = credential("ghcr.io", "octocat");
    private final RegistryCredential dockerHub = credential("docker.io", "whale");

    @Test
    void findsTheCredentialOfAnImagesRegistry() {
        RegistryCredentials credentials = RegistryCredentials.NONE.with(ghcr).with(dockerHub);

        assertThat(credentials.forRegistry(new ImageRepository("ghcr.io", "owner/image"))).contains(ghcr);
        assertThat(credentials.forRegistry(new ImageRepository("docker.io", "ollama/ollama"))).contains(dockerHub);
        assertThat(credentials.forRegistry(new ImageRepository("quay.io", "owner/image"))).isEmpty();
    }

    @Test
    void replacesTheCredentialOfTheSameRegistry() {
        RegistryCredential replacement = credential("https://ghcr.io", "other");

        RegistryCredentials credentials = RegistryCredentials.NONE.with(ghcr).with(replacement);

        assertThat(credentials.all()).containsExactly(replacement);
    }

    @Test
    void removesTheCredentialOfARegistry() {
        RegistryCredentials credentials = RegistryCredentials.NONE.with(ghcr).with(dockerHub).without(new RegistryHost("ghcr.io"));

        assertThat(credentials.all()).containsExactly(dockerHub);
    }

    @Test
    void rejectsTwoCredentialsForOneRegistry() {
        assertThatThrownBy(() -> new RegistryCredentials(List.of(ghcr, credential("ghcr.io", "other"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void summarizesWithoutTheSecretSortedByRegistry() {
        List<RegistryCredentialSummary> summaries = RegistryCredentials.NONE.with(ghcr).with(dockerHub).summaries();

        assertThat(summaries).extracting(summary -> summary.registry().value()).containsExactly("docker.io", "ghcr.io");
        assertThat(summaries.toString()).doesNotContain("s3cret");
    }

    @Test
    void rejectsABlankUserName() {
        assertThatThrownBy(() -> credential("ghcr.io", " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverShowsTheSecretInItsText() {
        assertThat(ghcr.toString()).doesNotContain("s3cret").contains("****");
    }

    private RegistryCredential credential(String registry, String userName) {
        return new RegistryCredential(new RegistryHost(registry), userName, new Secret("s3cret"), Instant.parse("2026-11-15T10:00:00Z"));
    }
}
