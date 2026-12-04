package com.linkintersystems.myai.application.throughput;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Optional;

@FunctionalInterface
public interface RoutedServices {

    Optional<LlmServiceId> idOf(String routedService);
}
