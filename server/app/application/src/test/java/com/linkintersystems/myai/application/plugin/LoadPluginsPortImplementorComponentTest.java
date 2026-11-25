package com.linkintersystems.myai.application.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.port.in.plugin.PluginLoadReport;
import com.linkintersystems.myai.port.out.plugin.BundledPluginsPortMock;
import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginArchiveDigest;
import com.linkintersystems.myai.port.out.plugin.PluginClassLoadingPortMock;
import com.linkintersystems.myai.port.out.plugin.PluginDirectoryPortMock;
import com.linkintersystems.myai.port.out.plugin.UnreadablePluginArchive;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoadPluginsPortImplementorComponentTest {

    private final BundledPluginsPortMock bundled = new BundledPluginsPortMock();
    private final PluginDirectoryPortMock directory = new PluginDirectoryPortMock();
    private final PluginClassLoadingPortMock classLoading = new PluginClassLoadingPortMock();
    private final PluginRegistry registry = new PluginRegistry();
    private final LoadPluginsPortImplementor loader = new LoadPluginsPortImplementor(bundled, directory, classLoading,
            new PluginApiVersion("1.2"), registry);

    @Test
    void firstStartSeedsAllBundledPlugins() {
        bundled.put(archive("bundled", "ollama", "1.0"));
        bundled.put(archive("bundled", "strata", "1.0"));

        PluginLoadReport report = loader.loadPlugins();

        assertThat(directory.isInitialized()).isTrue();
        assertThat(ids(report)).containsExactly("ollama", "strata");
        assertThat(registry.find(new PluginId("ollama"))).isPresent();
    }

    @Test
    void firstStartListsTheBundledPluginsForAutomaticUpdates() {
        bundled.put(archive("bundled", "ollama", "1.0"));
        bundled.put(archive("bundled", "strata", "1.0"));

        loader.loadPlugins();

        assertThat(directory.automaticUpdateEntries()).containsExactly("ollama", "strata");
    }

    @Test
    void firstStartKeepsAnExistingAutomaticUpdateList() {
        directory.putAutomaticUpdateEntry("+strata");
        bundled.put(archive("bundled", "ollama", "1.0"));

        loader.loadPlugins();

        assertThat(directory.automaticUpdateEntries()).containsExactly("+strata");
    }

    @Test
    void laterStartDoesNotReinstallDeletedPlugins() {
        directory.initialize();
        bundled.put(archive("bundled", "ollama", "1.0"));

        assertThat(loader.loadPlugins().loaded()).isEmpty();
    }

    @Test
    void plainEntryUpdatesPresentPluginToNewerBundledVersion() {
        directory.initialize();
        directory.put(archive("plugins", "ollama", "1.0"));
        bundled.put(archive("bundled", "ollama", "1.1"));
        directory.putAutomaticUpdateEntry("ollama");

        loader.loadPlugins();

        assertThat(directory.archives()).extracting(a -> a.descriptor().version()).containsExactly(new PluginVersion("1.1"));
    }

    @Test
    void plainEntryUpdatesPresentPluginRebuiltWithTheSameVersion() {
        directory.initialize();
        directory.put(archive("plugins", "ollama", "1.0", "old build"));
        directory.put(archive("plugins", "strata", "1.0", "same build"));
        bundled.put(archive("bundled", "ollama", "1.0", "new build"));
        bundled.put(archive("bundled", "strata", "1.0", "same build"));
        directory.putAutomaticUpdateEntry("ollama");
        directory.putAutomaticUpdateEntry("strata");

        loader.loadPlugins();

        assertThat(directory.archives()).extracting(a -> a.file().getParent().toString(), a -> a.digest().value())
                .containsExactlyInAnyOrder(tuple("plugins", "same build"), tuple("bundled", "new build"));
    }

    @Test
    void plainEntryDoesNotInstallMissingPluginButPlusEntryDoes() {
        directory.initialize();
        bundled.put(archive("bundled", "ollama", "1.0"));
        bundled.put(archive("bundled", "strata", "1.0"));
        directory.putAutomaticUpdateEntry("ollama");
        directory.putAutomaticUpdateEntry("+strata");

        assertThat(ids(loader.loadPlugins())).containsExactly("strata");
    }

    @Test
    void neverDowngradesAndIgnoresUnlistedPlugins() {
        directory.initialize();
        directory.put(archive("plugins", "ollama", "2.0"));
        directory.put(archive("plugins", "strata", "1.0"));
        bundled.put(archive("bundled", "ollama", "1.0"));
        bundled.put(archive("bundled", "strata", "1.5"));
        directory.putAutomaticUpdateEntry("+ollama");

        loader.loadPlugins();

        assertThat(directory.archives()).extracting(a -> a.descriptor().version().toString()).containsExactly("2.0", "1.0");
    }

    @Test
    void rejectsPluginsBuiltAgainstAnIncompatibleApi() {
        directory.initialize();
        directory.put(new PluginArchive(descriptor("future", "1.0", "1.3"), Path.of("plugins/future.jar"), new PluginArchiveDigest("future")));

        PluginLoadReport report = loader.loadPlugins();

        assertThat(report.loaded()).isEmpty();
        assertThat(report.rejected()).singleElement()
                .satisfies(rejected -> assertThat(rejected.reason()).contains("1.3").contains("1.2"));
    }

    @Test
    void rejectsDuplicateIdsUnreadableArchivesAndFailedLoads() {
        directory.initialize();
        PluginArchive broken = archive("plugins", "broken", "1.0");
        directory.put(archive("plugins", "ollama", "1.0"));
        directory.put(new PluginArchive(descriptor("ollama", "1.1", "1.0"), Path.of("plugins/ollama-copy.jar"), new PluginArchiveDigest("copy")));
        directory.put(broken);
        directory.putUnreadable(new UnreadablePluginArchive(Path.of("plugins/garbage.jar"), "no manifest"));
        classLoading.failOn(broken);

        PluginLoadReport report = loader.loadPlugins();

        assertThat(ids(report)).containsExactly("ollama");
        assertThat(report.rejected()).extracting(rejected -> rejected.plugin())
                .containsExactlyInAnyOrder("plugins/garbage.jar", "plugins/ollama-copy.jar", "plugins/broken-1.0.jar");
    }

    @Test
    void rejectsPluginsThatImplementMoreThanOnePluginKind() {
        directory.initialize();
        PluginArchive mixed = archive("plugins", "mixed", "1.0");
        directory.put(mixed);
        classLoading.provide(mixed, new LlmServiceAndRoutingPlugin());

        PluginLoadReport report = loader.loadPlugins();

        assertThat(report.loaded()).isEmpty();
        assertThat(report.rejected()).singleElement()
                .satisfies(rejected -> assertThat(rejected.reason()).contains("exactly one").contains("LlmServicePlugin, RoutingPlugin"));
    }

    private PluginArchive archive(String directory, String id, String version) {
        return archive(directory, id, version, id + "-" + version);
    }

    private PluginArchive archive(String directory, String id, String version, String digest) {
        return new PluginArchive(descriptor(id, version, "1.0"), Path.of(directory, id + "-" + version + ".jar"),
                new PluginArchiveDigest(digest));
    }

    private PluginDescriptor descriptor(String id, String version, String apiVersion) {
        return new PluginDescriptor(new PluginId(id), new PluginVersion(version), new PluginApiVersion(apiVersion));
    }

    private List<String> ids(PluginLoadReport report) {
        return report.loaded().stream().map(descriptor -> descriptor.id().value()).toList();
    }

    private static final class LlmServiceAndRoutingPlugin implements LlmServicePlugin, RoutingPlugin {

        @Override
        public List<LlmServiceType> llmServiceTypes() {
            return List.of();
        }

        @Override
        public List<RoutingStrategyType> routingStrategyTypes() {
            return List.of();
        }
    }
}
