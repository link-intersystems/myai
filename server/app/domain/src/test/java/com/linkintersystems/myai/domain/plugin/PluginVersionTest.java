package com.linkintersystems.myai.domain.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PluginVersionTest {

    @Test
    void comparesSegmentsNumerically() {
        assertThat(new PluginVersion("1.10.0").isNewerThan(new PluginVersion("1.9.3"))).isTrue();
        assertThat(new PluginVersion("1.9.3").isNewerThan(new PluginVersion("1.10.0"))).isFalse();
    }

    @Test
    void isNotNewerThanItself() {
        assertThat(new PluginVersion("2.0").isNewerThan(new PluginVersion("2.0"))).isFalse();
        assertThat(new PluginVersion("2.0")).isEqualTo(new PluginVersion("2.0")).hasSameHashCodeAs(new PluginVersion("2.0"));
    }

    @Test
    void rejectsNonNumericVersions() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PluginVersion("1.0-SNAPSHOT"));
    }
}
