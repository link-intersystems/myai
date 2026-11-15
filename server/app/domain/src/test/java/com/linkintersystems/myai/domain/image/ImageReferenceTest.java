package com.linkintersystems.myai.domain.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ImageReferenceTest {

    @Test
    void anImageWithoutRegistryIsOnDockerHub() {
        assertThat(new ImageReference("ollama/ollama:0.12.3-rocm").repository()).isEqualTo(new ImageRepository("docker.io", "ollama/ollama"));
        assertThat(new ImageReference("docker.io/searxng/searxng:latest").repository())
                .isEqualTo(new ImageRepository("docker.io", "searxng/searxng"));
        assertThat(new ImageReference("index.docker.io/ollama/ollama").repository()).isEqualTo(new ImageRepository("docker.io", "ollama/ollama"));
    }

    @Test
    void officialImagesAreInTheLibraryNamespace() {
        assertThat(new ImageReference("ubuntu:24.04").repository()).isEqualTo(new ImageRepository("docker.io", "library/ubuntu"));
        assertThat(new ImageReference("docker.io/ubuntu").repository()).isEqualTo(new ImageRepository("docker.io", "library/ubuntu"));
    }

    @Test
    void aFirstSegmentWithADotAPortOrLocalhostIsTheRegistry() {
        assertThat(new ImageReference("ghcr.io/open-webui/open-webui:main").repository())
                .isEqualTo(new ImageRepository("ghcr.io", "open-webui/open-webui"));
        assertThat(new ImageReference("registry.local:5000/team/app:1.0").repository())
                .isEqualTo(new ImageRepository("registry.local:5000", "team/app"));
        assertThat(new ImageReference("localhost/app").repository()).isEqualTo(new ImageRepository("localhost", "app"));
    }

    @Test
    void theTagFollowsTheLastColonAfterTheLastSlash() {
        assertThat(new ImageReference("registry.local:5000/team/app:1.0").tag()).contains("1.0");
        assertThat(new ImageReference("registry.local:5000/team/app").tag()).contains("latest");
        assertThat(new ImageReference("ollama/ollama").tag()).contains("latest");
    }

    @Test
    void aDigestIsNotPartOfTheTag() {
        ImageReference tagged = new ImageReference("ollama/ollama:0.12.3@sha256:abc");
        assertThat(tagged.tag()).contains("0.12.3");
        assertThat(tagged.repository()).isEqualTo(new ImageRepository("docker.io", "ollama/ollama"));
        assertThat(new ImageReference("ollama/ollama@sha256:abc").tag()).isEmpty();
    }

    @Test
    void anotherTagKeepsTheNameAsWrittenAndDropsTheDigest() {
        assertThat(new ImageReference("ollama/ollama:0.12.3-rocm@sha256:abc").withTag("0.13.1-rocm"))
                .isEqualTo(new ImageReference("ollama/ollama:0.13.1-rocm"));
        assertThat(new ImageReference("registry.local:5000/team/app").withTag("2")).isEqualTo(new ImageReference("registry.local:5000/team/app:2"));
    }

    @Test
    void rejectsBlankReferences() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageReference(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageReference("ollama/ollama "));
    }
}
