package com.linkintersystems.myai.boot;

import java.nio.file.Path;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("myai")
public record ServiceProperties(@DefaultValue("data") Path dataDir,
        @DefaultValue("http://myai:8080/router") String routerUrl, @DefaultValue("false") boolean safeStart) {

    public ServiceProperties {
        Objects.requireNonNull(dataDir, "dataDir");
        Objects.requireNonNull(routerUrl, "routerUrl");
    }
}
