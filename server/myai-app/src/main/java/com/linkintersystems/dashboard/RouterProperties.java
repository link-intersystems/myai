package com.linkintersystems.dashboard;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Names of the {@code dashboard.servers} entries the router uses: the one running the routed models
 * and the one running the classifier model. Without them the router page cannot offer installed models.
 */
@ConfigurationProperties("router")
public record RouterProperties(String modelServer, String classifierServer) {
}
