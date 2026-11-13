package com.linkintersystems.myai.boot;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("myai.devices")
public record DeviceProperties(@DefaultValue("/sys") Path sysRoot, @DefaultValue("/proc") Path procRoot,
        @DefaultValue({"0x1002:0x13c0", "0x1002:0x164e"}) Set<String> integratedGpus) {

    public DeviceProperties {
        Objects.requireNonNull(sysRoot, "sysRoot");
        Objects.requireNonNull(procRoot, "procRoot");
        Objects.requireNonNull(integratedGpus, "integratedGpus");
    }
}
