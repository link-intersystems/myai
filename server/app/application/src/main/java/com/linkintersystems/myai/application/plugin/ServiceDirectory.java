package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.List;
import java.util.Optional;

public interface ServiceDirectory extends RoutingContext {

    ServiceDirectory NONE = new ServiceDirectory() {
        @Override
        public List<RoutingTarget> services() {
            return List.of();
        }

        @Override
        public Optional<ServiceConnection> connectionTo(String service) {
            return Optional.empty();
        }

        @Override
        public List<String> modelsOf(String service) {
            return List.of();
        }
    };

    List<String> modelsOf(String service);
}
