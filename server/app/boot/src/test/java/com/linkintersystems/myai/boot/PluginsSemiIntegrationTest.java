package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.application.plugin.PluginPageContext;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginsSemiIntegrationTest {

    private static final PluginId GREETING = new PluginId("greeting");

    @TempDir
    private Path root;

    @Test
    void seedsTheBundledPluginsOnFirstStartAndServesTheirAssets() throws Exception {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));

        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(root.resolve("plugins/greeting-1.0.jar")).exists();
            assertThat(root.resolve("plugins/.initialized")).exists();
            HttpResponse<String> asset = myai.get("/plugins/greeting/greeting.css");
            assertThat(asset.statusCode()).isEqualTo(200);
            assertThat(asset.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/css"));
            assertThat(asset.body()).contains(".greeting");
        }
    }

    @Test
    void loadsThePluginInItsOwnClassLoaderAndRendersItsTemplatesWithThymeleaf() throws Exception {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));

        try (RunningMyai myai = new RunningMyai(root)) {
            LoadedPlugin greeting = myai.bean(PluginRegistry.class).find(GREETING).orElseThrow();
            assertThat(greeting.plugin().getClass().getClassLoader()).isNotSameAs(getClass().getClassLoader());
            PluginPageContext page = new PluginPageContext(greeting.resources(), myai.bean(TemplateRenderingPort.class),
                    ServiceDirectory.NONE);
            assertThat(page.render("greeting", Map.of("name", "<World>")).value()).contains("Hello &lt;World&gt;");
        }
    }

    @Test
    void rejectsPluginsBuiltAgainstAnIncompatibleApi() throws Exception {
        new TestPluginJar("2.0").writeTo(root.resolve("bundled"));

        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(myai.bean(PluginRegistry.class).all()).isEmpty();
            assertThat(myai.get("/plugins/greeting/greeting.css").statusCode()).isEqualTo(404);
        }
    }

    @Test
    void doesNotServeTemplatesAsAssets() throws Exception {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));

        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(myai.get("/plugins/greeting/templates/greeting.html").statusCode()).isEqualTo(404);
        }
    }
}
