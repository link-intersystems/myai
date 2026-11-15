package com.linkintersystems.myai.domain.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PluginApiVersionTest {

    private final PluginApiVersion provided = new PluginApiVersion("1.3");

    @Test
    void isSatisfiedBySameMajorAndEqualOrHigherMinor() {
        assertThat(new PluginApiVersion("1.0").isSatisfiedBy(provided)).isTrue();
        assertThat(new PluginApiVersion("1.3").isSatisfiedBy(provided)).isTrue();
    }

    @Test
    void isNotSatisfiedByLowerMinorOrOtherMajor() {
        assertThat(new PluginApiVersion("1.4").isSatisfiedBy(provided)).isFalse();
        assertThat(new PluginApiVersion("2.0").isSatisfiedBy(provided)).isFalse();
        assertThat(new PluginApiVersion("0.9").isSatisfiedBy(provided)).isFalse();
    }

    @Test
    void rejectsOtherFormats() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PluginApiVersion("1"));
        assertThatIllegalArgumentException().isThrownBy(() -> new PluginApiVersion("1.0.0"));
    }
}
