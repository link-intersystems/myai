package com.linkintersystems.myai.plugin.api;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record ContainerSpec(String image, List<String> entrypoint, List<String> command,
        Map<String, String> environment, List<String> deviceNodes, List<String> groups, List<ContainerVolume> volumes, List<HostMount> hostMounts,
        long shmSizeBytes, boolean unlimitedMemlock, Duration stopTimeout, int apiPort,
        Optional<ImageBuildContext> buildContext) {

    public ContainerSpec {
        Objects.requireNonNull(image, "image");
        entrypoint = List.copyOf(Objects.requireNonNull(entrypoint, "entrypoint"));
        command = List.copyOf(Objects.requireNonNull(command, "command"));
        environment = Map.copyOf(Objects.requireNonNull(environment, "environment"));
        deviceNodes = List.copyOf(Objects.requireNonNull(deviceNodes, "deviceNodes"));
        groups = List.copyOf(Objects.requireNonNull(groups, "groups"));
        volumes = List.copyOf(Objects.requireNonNull(volumes, "volumes"));
        hostMounts = List.copyOf(Objects.requireNonNull(hostMounts, "hostMounts"));
        Objects.requireNonNull(stopTimeout, "stopTimeout");
        Objects.requireNonNull(buildContext, "buildContext");
        if (image.isBlank() || shmSizeBytes < 0 || stopTimeout.isNegative() || apiPort < 1 || apiPort > 65535) {
            throw new IllegalArgumentException("Invalid container spec for image " + image);
        }
    }

    public ContainerSpec(String image, List<String> entrypoint, List<String> command, Map<String, String> environment,
            List<String> deviceNodes, List<String> groups, List<ContainerVolume> volumes, List<HostMount> hostMounts,
            long shmSizeBytes, boolean unlimitedMemlock, Duration stopTimeout, int apiPort) {
        this(image, entrypoint, command, environment, deviceNodes, groups, volumes, hostMounts, shmSizeBytes,
                unlimitedMemlock, stopTimeout, apiPort, Optional.empty());
    }

    public static final class Builder {

        private final String image;
        private final int apiPort;
        private List<String> entrypoint = List.of();
        private List<String> command = List.of();
        private final Map<String, String> environment = new LinkedHashMap<>();
        private final List<String> deviceNodes = new ArrayList<>();
        private final List<String> groups = new ArrayList<>();
        private final List<ContainerVolume> volumes = new ArrayList<>();
        private final List<HostMount> hostMounts = new ArrayList<>();
        private long shmSizeBytes;
        private boolean unlimitedMemlock;
        private Duration stopTimeout = Duration.ofSeconds(10);
        private Optional<ImageBuildContext> buildContext = Optional.empty();

        public Builder(String image, int apiPort) {
            this.image = Objects.requireNonNull(image, "image");
            this.apiPort = apiPort;
        }

        public Builder entrypoint(List<String> entrypoint) {
            this.entrypoint = List.copyOf(entrypoint);
            return this;
        }

        public Builder command(List<String> command) {
            this.command = List.copyOf(command);
            return this;
        }

        public Builder environment(String name, String value) {
            environment.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(value, "value"));
            return this;
        }

        public Builder deviceNode(String path) {
            deviceNodes.add(Objects.requireNonNull(path, "path"));
            return this;
        }

        public Builder group(String group) {
            groups.add(Objects.requireNonNull(group, "group"));
            return this;
        }

        public Builder volume(ContainerVolume volume) {
            volumes.add(Objects.requireNonNull(volume, "volume"));
            return this;
        }

        public Builder hostMount(HostMount mount) {
            hostMounts.add(Objects.requireNonNull(mount, "mount"));
            return this;
        }

        public Builder shmSizeBytes(long bytes) {
            this.shmSizeBytes = bytes;
            return this;
        }

        public Builder unlimitedMemlock() {
            this.unlimitedMemlock = true;
            return this;
        }

        public Builder stopTimeout(Duration timeout) {
            this.stopTimeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        public Builder buildContext(ImageBuildContext context) {
            this.buildContext = Optional.of(Objects.requireNonNull(context, "context"));
            return this;
        }

        public ContainerSpec build() {
            return new ContainerSpec(image, entrypoint, command, environment, deviceNodes, groups, volumes, hostMounts,
                    shmSizeBytes,
                    unlimitedMemlock, stopTimeout, apiPort, buildContext);
        }
    }
}
