package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.domain.plugin.AutomaticUpdatePolicy;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.UpdateRule;
import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class PluginSynchronization {

    List<PluginInstallation> plan(List<PluginArchive> bundled, List<PluginArchive> installed,
            AutomaticUpdatePolicy policy) {
        return policy.rules().entrySet().stream()
                .flatMap(rule -> installationFor(rule, bundled, installed).stream())
                .toList();
    }

    private Optional<PluginInstallation> installationFor(Map.Entry<PluginId, UpdateRule> rule,
            List<PluginArchive> bundled, List<PluginArchive> installed) {
        return find(bundled, rule.getKey()).flatMap(bundledArchive -> find(installed, rule.getKey())
                .map(installedArchive -> update(installedArchive, bundledArchive))
                .orElseGet(() -> installIfAllowed(rule.getValue(), bundledArchive)));
    }

    private Optional<PluginInstallation> update(PluginArchive installed, PluginArchive bundled) {
        return isNewer(bundled, installed) || isRebuilt(bundled, installed)
                ? Optional.of(new PluginInstallation.Replace(installed, bundled)) : Optional.empty();
    }

    private boolean isNewer(PluginArchive bundled, PluginArchive installed) {
        return bundled.descriptor().version().isNewerThan(installed.descriptor().version());
    }

    private boolean isRebuilt(PluginArchive bundled, PluginArchive installed) {
        return bundled.descriptor().version().equals(installed.descriptor().version())
                && !bundled.digest().equals(installed.digest());
    }

    private Optional<PluginInstallation> installIfAllowed(UpdateRule rule, PluginArchive bundled) {
        return rule == UpdateRule.INSTALL_OR_UPDATE
                ? Optional.of(new PluginInstallation.Install(bundled))
                : Optional.empty();
    }

    private Optional<PluginArchive> find(List<PluginArchive> archives, PluginId id) {
        return archives.stream().filter(archive -> archive.descriptor().id().equals(id)).findFirst();
    }
}
