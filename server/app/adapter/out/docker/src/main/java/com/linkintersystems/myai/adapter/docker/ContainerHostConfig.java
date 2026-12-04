package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.model.AccessMode;
import com.github.dockerjava.api.model.Bind;
import com.github.dockerjava.api.model.Device;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.Ulimit;
import com.github.dockerjava.api.model.Volume;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.HostMount;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

final class ContainerHostConfig {

    private static final String NAME_PREFIX = "myai-";

    private final List<String> deviceGroups;

    ContainerHostConfig(List<String> deviceGroups) {
        this.deviceGroups = List.copyOf(Objects.requireNonNull(deviceGroups, "deviceGroups"));
    }

    HostConfig of(LlmServiceId service, ContainerSpec spec, String network) {
        HostConfig host = HostConfig.newHostConfig()
                .withNetworkMode(network)
                .withDevices(spec.deviceNodes().stream().map(node -> new Device("rwm", node, node)).toList())
                .withGroupAdd(groups(spec))
                .withBinds(Stream.concat(spec.volumes().stream().map(volume -> bind(service, volume)),
                        spec.hostMounts().stream().map(this::bind)).toList());
        if (spec.shmSizeBytes() > 0) {
            host.withShmSize(spec.shmSizeBytes());
        }
        if (spec.unlimitedMemlock()) {
            host.withUlimits(List.of(new Ulimit("memlock", -1L, -1L)));
        }
        return host;
    }

    private List<String> groups(ContainerSpec spec) {
        Stream<String> deviceAccess = spec.deviceNodes().isEmpty() ? Stream.empty() : deviceGroups.stream();
        return Stream.concat(spec.groups().stream(), deviceAccess).distinct().toList();
    }

    private Bind bind(HostMount mount) {
        return new Bind(mount.hostPath(), new Volume(mount.target()), mount.readOnly() ? AccessMode.ro : AccessMode.rw);
    }

    private Bind bind(LlmServiceId service, ContainerVolume volume) {
        String name = NAME_PREFIX + service.value() + "-" + volume.name();
        return new Bind(name, new Volume(volume.target()), volume.readOnly() ? AccessMode.ro : AccessMode.rw);
    }
}
