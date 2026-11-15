package com.linkintersystems.myai.adapter.thymeleaf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ThymeleafTemplateRenderingPortImplementorTest {

    private final ThymeleafTemplateRenderingPortImplementor renderer = new ThymeleafTemplateRenderingPortImplementor();

    @Test
    void rendersTemplateSourceWithVariablesEscaped() {
        String html = renderer.render("<p th:text=\"${name}\">x</p>", Map.of("name", "<b>Strata</b>"));

        assertThat(html).isEqualTo("<p>&lt;b&gt;Strata&lt;/b&gt;</p>");
    }
}
