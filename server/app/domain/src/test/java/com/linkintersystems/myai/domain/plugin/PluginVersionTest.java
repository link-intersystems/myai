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
    void ordersASnapshotBeforeItsReleaseAndAfterThePreviousRelease() {
        assertThat(new PluginVersion("1.0.1").isNewerThan(new PluginVersion("1.0.1-SNAPSHOT"))).isTrue();
        assertThat(new PluginVersion("1.0.1-SNAPSHOT").isNewerThan(new PluginVersion("1.0.0"))).isTrue();
        assertThat(new PluginVersion("1.0.1-SNAPSHOT")).isNotEqualTo(new PluginVersion("1.0.1"));
    }

    @Test
    void rejectsOtherVersions() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PluginVersion("1.0-rc1"));
        assertThatIllegalArgumentException().isThrownBy(() -> new PluginVersion("1.0-snapshot"));
    }
}
