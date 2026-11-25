package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.domain.plugin.AutomaticUpdatePolicy;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.port.in.plugin.LoadPluginsPort;
import com.linkintersystems.myai.port.in.plugin.PluginLoadReport;
import com.linkintersystems.myai.port.in.plugin.RejectedPlugin;
import com.linkintersystems.myai.port.out.plugin.BundledPluginsPort;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginArchiveListing;
import com.linkintersystems.myai.port.out.plugin.PluginClassLoadingPort;
import com.linkintersystems.myai.port.out.plugin.PluginDirectoryPort;
import com.linkintersystems.myai.port.out.plugin.PluginLoadingException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class LoadPluginsPortImplementor implements LoadPluginsPort {

    private final BundledPluginsPort bundledPlugins;
    private final PluginDirectoryPort pluginDirectory;
    private final PluginClassLoadingPort classLoading;
    private final PluginApiVersion coreApiVersion;
    private final PluginRegistry registry;

    public LoadPluginsPortImplementor(BundledPluginsPort bundledPlugins, PluginDirectoryPort pluginDirectory,
            PluginClassLoadingPort classLoading, PluginApiVersion coreApiVersion, PluginRegistry registry) {
        this.bundledPlugins = Objects.requireNonNull(bundledPlugins, "bundledPlugins");
        this.pluginDirectory = Objects.requireNonNull(pluginDirectory, "pluginDirectory");
        this.classLoading = Objects.requireNonNull(classLoading, "classLoading");
        this.coreApiVersion = Objects.requireNonNull(coreApiVersion, "coreApiVersion");
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    @Override
    public PluginLoadReport loadPlugins() {
        synchronizeWithBundledPlugins();
        PluginArchiveListing installed = pluginDirectory.installedPlugins();
        List<RejectedPlugin> rejected = new ArrayList<>(unreadable(installed));
        List<LoadedPlugin> loaded = load(installed.archives(), rejected);
        registry.register(loaded);
        return new PluginLoadReport(descriptors(loaded), rejected);
    }

    private void synchronizeWithBundledPlugins() {
        List<PluginArchive> bundled = bundledPlugins.bundledPlugins().archives();
        if (pluginDirectory.isInitialized()) {
            applyAutomaticUpdates(bundled);
        } else {
            seed(bundled);
        }
    }

    private void seed(List<PluginArchive> bundled) {
        bundled.forEach(pluginDirectory::install);
        pluginDirectory.createAutomaticUpdateEntries(bundled.stream()
                .map(archive -> archive.descriptor().id().value())
                .toList());
        pluginDirectory.markInitialized();
    }

    private void applyAutomaticUpdates(List<PluginArchive> bundled) {
        AutomaticUpdatePolicy policy = new AutomaticUpdatePolicy(pluginDirectory.automaticUpdateEntries());
        List<PluginArchive> installed = pluginDirectory.installedPlugins().archives();
        new PluginSynchronization().plan(bundled, installed, policy)
                .forEach(installation -> installation.applyTo(pluginDirectory));
    }

    private List<RejectedPlugin> unreadable(PluginArchiveListing listing) {
        return listing.unreadable().stream()
                .map(archive -> new RejectedPlugin(archive.file().toString(), archive.reason()))
                .toList();
    }

    private List<LoadedPlugin> load(List<PluginArchive> archives, List<RejectedPlugin> rejected) {
        List<LoadedPlugin> loaded = new ArrayList<>();
        Set<PluginId> seen = new HashSet<>();
        for (PluginArchive archive : archives) {
            PluginDescriptor descriptor = archive.descriptor();
            if (!descriptor.apiVersion().isSatisfiedBy(coreApiVersion)) {
                rejected.add(rejection(archive, "built against plugin API " + descriptor.apiVersion()
                        + ", but this app provides " + coreApiVersion));
            } else if (!seen.add(descriptor.id())) {
                rejected.add(rejection(archive, "another plugin with id " + descriptor.id() + " is installed"));
            } else {
                loadInto(loaded, archive, rejected);
            }
        }
        return loaded;
    }

    private void loadInto(List<LoadedPlugin> loaded, PluginArchive archive, List<RejectedPlugin> rejected) {
        try {
            LoadedPlugin plugin = classLoading.load(archive);
            Optional<String> problem = problemOf(plugin);
            if (problem.isPresent()) {
                rejected.add(rejection(archive, problem.get()));
                return;
            }
            loaded.add(plugin);
        } catch (PluginLoadingException e) {
            rejected.add(rejection(archive, e.getMessage()));
        }
    }

    private Optional<String> problemOf(LoadedPlugin plugin) {
        return new PluginKinds(plugin.plugin()).problem()
                .or(() -> new PluginWebInterfaceNames(plugin).problem());
    }

    private RejectedPlugin rejection(PluginArchive archive, String reason) {
        return new RejectedPlugin(archive.file().toString(), reason);
    }

    private List<PluginDescriptor> descriptors(List<LoadedPlugin> loaded) {
        return loaded.stream().map(LoadedPlugin::descriptor).toList();
    }
}
