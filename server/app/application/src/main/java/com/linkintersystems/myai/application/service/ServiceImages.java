package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ServiceImages {

    private static final Logger LOG = System.getLogger(ServiceImages.class.getName());

    private final LlmServiceTypes types;
    private final LlmServiceConfigs configs;

    ServiceImages(LlmServiceTypes types, LlmServiceConfigs configs) {
        this.types = Objects.requireNonNull(types, "types");
        this.configs = Objects.requireNonNull(configs, "configs");
    }

    List<ServiceImage> of(List<LlmService> services, List<LlmDevice> found) {
        return services.stream().flatMap(service -> of(service, found).stream()).toList();
    }

    Optional<ServiceImage> of(LlmService service, List<LlmDevice> found) {
        Optional<ManagedLlmServiceType> type = types.find(service.type()).map(ProvidedLlmServiceType::type)
                .filter(ManagedLlmServiceType.class::isInstance).map(ManagedLlmServiceType.class::cast);
        if (type.isEmpty()) {
            return Optional.empty();
        }
        try {
            String image = type.get().containerSpec(configs.forContainer(service, found)).image();
            return Optional.of(new ServiceImage(service, new ImageReference(image), type.get()));
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Cannot tell the image of LLM service " + service.id().value(), e);
            return Optional.empty();
        }
    }
}
