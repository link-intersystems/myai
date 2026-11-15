package com.linkintersystems.myai.application.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPortMock;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PluginPageContextTest {

    private final PluginResourcesMock resources = new PluginResourcesMock();
    private final PluginPageContext context = new PluginPageContext(resources, new TemplateRenderingPortMock(),
            ServiceDirectory.NONE);

    @Test
    void rendersTheNamedTemplateFromThePluginWithItsVariables() {
        resources.put("templates/settings.html", "<p>${context}</p>");

        assertThat(context.render("settings", Map.of("context", 32768)).value()).isEqualTo("<p>32768</p>");
    }

    @Test
    void rejectsMissingTemplatesAndTemplatesOutsideTheTemplateDirectory() {
        assertThatIllegalArgumentException().isThrownBy(() -> context.render("missing", Map.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> context.render("../static/x", Map.of()));
    }
}
