package com.linkintersystems.myai.boot;

import java.util.List;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("myai.docker")
public record DockerProperties(@DefaultValue("unix:///var/run/docker.sock") String host,
        @DefaultValue("myai-llm") String network, @DefaultValue({}) List<String> deviceGroups) {

    public DockerProperties {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(network, "network");
        Objects.requireNonNull(deviceGroups, "deviceGroups");
    }
}
