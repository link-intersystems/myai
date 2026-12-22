package com.linkintersystems.myai.plugin.api;

/**
 * Where the core runs a {@link ModelManagement} command.
 */
public enum CommandSite {

    /** By exec in the running service's container. */
    SERVICE,

    /**
     * In a task container from the service's own {@link ContainerSpec} with the command as entrypoint, while the
     * service is stopped: with the service's volumes and host mounts and network access, but without devices and
     * published ports.
     */
    TASK_CONTAINER
}
