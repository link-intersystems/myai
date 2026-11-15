package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.image.BrowseImageVersionsPort;
import com.linkintersystems.myai.port.in.image.ImageVersionsUnavailableException;
import com.linkintersystems.myai.port.in.image.ImageVersionsView;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.registry.ImageRegistryException;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class BrowseImageVersionsPortImplementor implements BrowseImageVersionsPort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final SecretStorePort secrets;
    private final ListLlmDevicesPort devices;
    private final ImageRegistryPort registry;
    private final RegistryCredentialStorePort credentials;
    private final ImageUpdateCheckRepositoryPort checks;
    private final ImageUpdateSettingsRepositoryPort settings;
    private final Clock clock;

    public BrowseImageVersionsPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types, SecretStorePort secrets,
            ListLlmDevicesPort devices, ImageRegistryPort registry, RegistryCredentialStorePort credentials,
            ImageUpdateCheckRepositoryPort checks,
            ImageUpdateSettingsRepositoryPort settings, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.credentials = Objects.requireNonNull(credentials, "credentials");
        this.checks = Objects.requireNonNull(checks, "checks");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public ImageVersionsView versions(LlmServiceId service) {
        ServiceImage image = imageOf(service);
        new ImageUpdateChecks(credentialedRegistry(), checks, clock).run(List.of(image));
        ImageUpdateCheck check = checks.find(service).filter(found -> found.repository().equals(image.repository()))
                .orElseThrow(() -> new ImageVersionsUnavailableException(service));
        return new ImageVersionsViews().of(image, check);
    }

    @Override
    public Optional<String> digestOf(LlmServiceId service, String tag) {
        Objects.requireNonNull(tag, "tag");
        ServiceImage image = imageOf(service);
        try {
            return Optional.of(credentialedRegistry().digest(image.repository(), tag).value());
        } catch (ImageRegistryException e) {
            return Optional.empty();
        }
    }

    private ServiceImage imageOf(LlmServiceId id) {
        LlmService service = repository.find(Objects.requireNonNull(id, "id")).orElseThrow(() -> new LlmServiceNotFoundException(id));
        if (!settings.load().enabled()) {
            throw new ImageVersionsUnavailableException(id);
        }
        return new ServiceImages(types, new LlmServiceConfigs(secrets)).of(service, devices.devices())
                .orElseThrow(() -> new ImageVersionsUnavailableException(id));
    }

    private CredentialedRegistry credentialedRegistry() {
        return new CredentialedRegistry(registry, credentials);
    }
}
