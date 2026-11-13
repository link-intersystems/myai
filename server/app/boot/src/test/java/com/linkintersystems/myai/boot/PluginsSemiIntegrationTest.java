package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.application.plugin.PluginPageContext;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class PluginsSemiIntegrationTest {

    private static final PluginId GREETING = new PluginId("greeting");

    @TempDir
    private Path root;

    private ConfigurableApplicationContext context;

    @AfterEach
    void stop() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void seedsTheBundledPluginsOnFirstStartAndServesTheirAssets() throws Exception {
        new TestPluginJar("1.0").writeTo(bundled());

        start();

        assertThat(plugins().resolve("greeting-1.0.jar")).exists();
        assertThat(plugins().resolve(".initialized")).exists();
        HttpResponse<String> asset = get("/plugins/greeting/greeting.css");
        assertThat(asset.statusCode()).isEqualTo(200);
        assertThat(asset.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/css"));
        assertThat(asset.body()).contains(".greeting");
    }

    @Test
    void loadsThePluginInItsOwnClassLoaderAndRendersItsTemplatesWithThymeleaf() throws Exception {
        new TestPluginJar("1.0").writeTo(bundled());

        start();

        LoadedPlugin greeting = context.getBean(PluginRegistry.class).find(GREETING).orElseThrow();
        assertThat(greeting.plugin().getClass().getClassLoader()).isNotSameAs(getClass().getClassLoader());
        PluginPageContext page = new PluginPageContext(greeting.resources(), context.getBean(TemplateRenderingPort.class));
        assertThat(page.render("greeting", Map.of("name", "<World>")).value()).contains("Hello &lt;World&gt;");
    }

    @Test
    void rejectsPluginsBuiltAgainstAnIncompatibleApi() throws Exception {
        new TestPluginJar("2.0").writeTo(bundled());

        start();

        assertThat(context.getBean(PluginRegistry.class).all()).isEmpty();
        assertThat(get("/plugins/greeting/greeting.css").statusCode()).isEqualTo(404);
    }

    @Test
    void doesNotServeTemplatesAsAssets() throws Exception {
        new TestPluginJar("1.0").writeTo(bundled());

        start();

        assertThat(get("/plugins/greeting/templates/greeting.html").statusCode()).isEqualTo(404);
    }

    private void start() {
        context = new SpringApplicationBuilder(MyaiApplication.class)
                .properties("server.port=0",
                        "myai.plugins.directory=" + plugins(),
                        "myai.plugins.bundled-directory=" + bundled())
                .run();
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        String port = context.getEnvironment().getRequiredProperty("local.server.port");
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private Path plugins() {
        return root.resolve("plugins");
    }

    private Path bundled() {
        return root.resolve("bundled");
    }
}
