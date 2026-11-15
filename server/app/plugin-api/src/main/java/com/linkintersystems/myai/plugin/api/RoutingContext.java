package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Optional;

public interface RoutingContext {

    List<RoutingTarget> services();

    Optional<ServiceConnection> connectionTo(String service);
}
