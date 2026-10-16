package com.linkintersystems.router;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

@ConfigurationProperties("router")
public record RouterProperties(String ollamaUrl,
                               String ollamaRouterUrl,
                               String ollamaApiKey,
                               String myaiAppUrl,
                               String routedModelId,
                               @DurationUnit(ChronoUnit.SECONDS) Duration configTimeout,
                               RouterConfig defaults) {
    public RouterProperties {
        ollamaUrl = stripTrailingSlashes(ollamaUrl);
        ollamaRouterUrl = stripTrailingSlashes(ollamaRouterUrl);
        myaiAppUrl = stripTrailingSlashes(myaiAppUrl);
        defaults.validate();
    }

    static String stripTrailingSlashes(String url) {
        return url.replaceAll("/+$", "");
    }
}
