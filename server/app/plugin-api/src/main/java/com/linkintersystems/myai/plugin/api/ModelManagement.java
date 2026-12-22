package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Lets the core run a model manager for the services of a {@link ManagedLlmServiceType} (API 1.16): it lists,
 * installs and removes the models in the service's model storage, whether the service is running or stopped.
 *
 * <p>The plugin decides and the core acts: every command is an argv (no shell unless the plugin calls one), run in the
 * service's image with its model storage mounted, by exec while the service runs and in a networked task container
 * while it is stopped ({@link CommandSite}). The core runs one command per service at a time, cancels one by stopping
 * its process or container, and may run an install again after a cancel, a handover between the sites or an app
 * restart: install commands must be safe to run twice and resume what is already downloaded. A command fails when it
 * exits with a non-zero code; the core then shows its last output lines.
 */
public interface ModelManagement {

    /**
     * The model storage inside the container, such as {@code /data}; the core measures its size and the free and total
     * space of the partition that holds it.
     */
    String storagePath();

    /** The command that prints the installed models, read by {@link #installedModels(String)}. */
    List<String> listCommand(LlmServiceConfig config, CommandSite site);

    /** The installed models in the output of the {@link #listCommand list command}. */
    List<InstalledModel> installedModels(String listOutput);

    /** The command that installs, or resumes installing, a model. */
    List<String> installCommand(LlmServiceConfig config, CommandSite site, String model);

    /** The progress shown in one output line of the install command, or empty for a line that shows none. */
    Optional<ModelProgress> installProgress(String line);

    /** The command that removes an installed model and the files only it uses. */
    List<String> removeCommand(LlmServiceConfig config, CommandSite site, String model);

    /** Why a model name cannot be installed, or empty when it can. */
    Optional<String> invalidModelName(String model);

    /** The names the install field suggests. */
    default List<String> suggestedModels(LlmServiceConfig config) {
        return List.of();
    }

    /** The model the service is set to serve, which the core never removes; empty for an open model selection. */
    default Optional<String> selectedModel(LlmServiceConfig config) {
        return Optional.empty();
    }

    /** The models the running service holds in memory. */
    default Set<String> loadedModels(ServiceConnection connection) {
        return Set.of();
    }
}
