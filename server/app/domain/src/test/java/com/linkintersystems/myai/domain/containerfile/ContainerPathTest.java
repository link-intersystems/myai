package com.linkintersystems.myai.domain.containerfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ContainerPathTest {

    @Test
    void normalisesDotSegmentsAndRepeatedSlashes() {
        assertThat(new ContainerPath("/a/./b/../c//d/").value()).isEqualTo("/a/c/d");
        assertThat(new ContainerPath("/..").value()).isEqualTo("/");
        assertThat(new ContainerPath("/").value()).isEqualTo("/");
    }

    @Test
    void rejectsRelativePathsAndNulBytes() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ContainerPath("etc/passwd"));
        assertThatIllegalArgumentException().isThrownBy(() -> new ContainerPath(""));
        assertThatIllegalArgumentException().isThrownBy(() -> new ContainerPath("/etc\0/passwd"));
    }

    @Test
    void knowsItsParentNameAndSegments() {
        ContainerPath log = new ContainerPath("/workspace/logs/server.log");

        assertThat(log.parent()).isEqualTo(new ContainerPath("/workspace/logs"));
        assertThat(log.name()).isEqualTo("server.log");
        assertThat(log.segments()).containsExactly("workspace", "logs", "server.log");
        assertThat(ContainerPath.ROOT.parent()).isEqualTo(ContainerPath.ROOT);
        assertThat(ContainerPath.ROOT.segments()).isEmpty();
        assertThat(ContainerPath.ROOT.isRoot()).isTrue();
    }

    @Test
    void resolvesANameOrALinkTargetAgainstItself() {
        ContainerPath logs = new ContainerPath("/workspace/logs");

        assertThat(logs.resolve("server.log")).isEqualTo(new ContainerPath("/workspace/logs/server.log"));
        assertThat(ContainerPath.ROOT.resolve("usr/bin")).isEqualTo(new ContainerPath("/usr/bin"));
        assertThat(logs.resolve("../config")).isEqualTo(new ContainerPath("/workspace/config"));
        assertThat(logs.resolve("/var/log")).isEqualTo(new ContainerPath("/var/log"));
    }
}
