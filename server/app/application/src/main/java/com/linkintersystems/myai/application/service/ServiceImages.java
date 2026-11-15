package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ServiceImages {

    private static final Logger LOG = System.getLogger(ServiceImages.class.getName());

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final SecretStorePort secrets;
    private final ListLlmDevicesPort devices;

    ServiceImages(LlmServiceRepositoryPort repository, LlmServiceTypes types, SecretStorePort secrets, ListLlmDevicesPort devices) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.devices = Objects.requireNonNull(devices, "devices");
    }

    List<ServiceImage> managed() {
        List<LlmDevice> found = devices.devices();
        return repository.findAll().stream().flatMap(service -> imageOf(service, found).stream()).toList();
    }

    private Optional<ServiceImage> imageOf(LlmService service, List<LlmDevice> found) {
        Optional<ManagedLlmServiceType> type = types.find(service.type()).map(ProvidedLlmServiceType::type)
                .filter(ManagedLlmServiceType.class::isInstance).map(ManagedLlmServiceType.class::cast);
        if (type.isEmpty()) {
            return Optional.empty();
        }
        try {
            String image = type.get().containerSpec(new LlmServiceConfigs(secrets).forContainer(service, found)).image();
            return Optional.of(new ServiceImage(service, new ImageReference(image), type.get()));
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Cannot tell the image of LLM service " + service.id().value(), e);
            return Optional.empty();
        }
    }
}
