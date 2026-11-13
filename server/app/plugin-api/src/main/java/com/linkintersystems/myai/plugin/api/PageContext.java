package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PageContext {

    Html render(String template, Map<String, Object> variables);

    List<RoutingTarget> services();

    List<String> modelsOf(String service);

    Optional<ServiceConnection> connectionTo(String service);
}
