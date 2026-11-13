package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginDirectoryPort;
import java.util.Objects;

sealed interface PluginInstallation {

    void applyTo(PluginDirectoryPort directory);

    record Install(PluginArchive bundled) implements PluginInstallation {

        public Install {
            Objects.requireNonNull(bundled, "bundled");
        }

        @Override
        public void applyTo(PluginDirectoryPort directory) {
            directory.install(bundled);
        }
    }

    record Replace(PluginArchive installed, PluginArchive bundled) implements PluginInstallation {

        public Replace {
            Objects.requireNonNull(installed, "installed");
            Objects.requireNonNull(bundled, "bundled");
        }

        @Override
        public void applyTo(PluginDirectoryPort directory) {
            directory.replace(installed, bundled);
        }
    }
}
