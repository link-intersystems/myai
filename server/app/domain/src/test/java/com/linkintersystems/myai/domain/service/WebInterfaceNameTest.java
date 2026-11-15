package com.linkintersystems.myai.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebInterfaceNameTest {

    @ParameterizedTest
    @ValueSource(strings = {"web", "admin-2", "ui"})
    void acceptsLowercaseLettersDigitsAndDashes(String name) {
        assertThat(new WebInterfaceName(name).value()).isEqualTo(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Web", "web ui", "-web", "web/x", "start", "files", "actions", "image-versions"})
    void rejectsOtherNamesAndThoseMyaiUsesItself(String name) {
        assertThatThrownBy(() -> new WebInterfaceName(name)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exportsByDefaultUntilAChoiceWasMade() {
        WebInterfaceName web = new WebInterfaceName("web");

        assertThat(WebInterfaceSelection.DEFAULTS.exports(web, true)).isTrue();
        assertThat(WebInterfaceSelection.DEFAULTS.exports(web, false)).isFalse();
        assertThat(new WebInterfaceSelection(Set.of()).exports(web, true)).isFalse();
        assertThat(new WebInterfaceSelection(Set.of(web)).exports(web, false)).isTrue();
    }
}
