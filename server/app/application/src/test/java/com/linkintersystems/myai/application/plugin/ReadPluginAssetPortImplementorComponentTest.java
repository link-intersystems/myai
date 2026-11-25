package com.linkintersystems.myai.application.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReadPluginAssetPortImplementorComponentTest {

    private final PluginRegistry registry = new PluginRegistry();
    private final PluginResourcesMock resources = new PluginResourcesMock();
    private final ReadPluginAssetPortImplementor assets = new ReadPluginAssetPortImplementor(registry);

    @BeforeEach
    void registerPlugin() {
        PluginDescriptor descriptor = new PluginDescriptor(new PluginId("strata"), new PluginVersion("1.0"),
                new PluginApiVersion("1.0"));
        registry.register(List.of(new LoadedPlugin(descriptor, (LlmServicePlugin) List::of, resources)));
        resources.put("static/roles.js", "roles();");
        resources.put("templates/settings.html", "<form></form>");
    }

    @Test
    void readsAssetsFromThePluginsStaticDirectory() {
        assertThat(assets.readAsset(new PluginId("strata"), new PluginResourcePath("roles.js")))
                .hasValueSatisfying(asset -> assertThat(new String(asset.content())).isEqualTo("roles();"));
    }

    @Test
    void doesNotServeResourcesOutsideTheStaticDirectory() {
        assertThat(assets.readAsset(new PluginId("strata"), new PluginResourcePath("templates/settings.html"))).isEmpty();
    }

    @Test
    void findsNothingForUnknownPlugins() {
        assertThat(assets.readAsset(new PluginId("ollama"), new PluginResourcePath("roles.js"))).isEmpty();
    }
}
