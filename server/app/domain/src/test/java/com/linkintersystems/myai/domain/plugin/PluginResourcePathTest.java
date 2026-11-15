package com.linkintersystems.myai.domain.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PluginResourcePathTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "/etc/passwd", "../secret", "a/../../b", "a//b", "a/./b", "a\\b", "a/"})
    void rejectsPathsThatLeaveTheirDirectory(String path) {
        assertThatIllegalArgumentException().isThrownBy(() -> new PluginResourcePath(path));
    }

    @Test
    void resolvesUnderADirectory() {
        assertThat(new PluginResourcePath("js/roles.js").under("static")).isEqualTo(new PluginResourcePath("static/js/roles.js"));
    }

    @Test
    void namesItsFile() {
        assertThat(new PluginResourcePath("js/roles.js").fileName()).isEqualTo("roles.js");
    }
}
