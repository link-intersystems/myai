package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.ImageUpdateSettings;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateCheckPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateProblem;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ImageUpdateCheckPortImplementor implements ImageUpdateCheckPort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final SecretStorePort secrets;
    private final ListLlmDevicesPort devices;
    private final ImageRegistryPort registry;
    private final RegistryCredentialStorePort credentials;
    private final ImageUpdateCheckRepositoryPort checks;
    private final ImageUpdateSettingsRepositoryPort settings;
    private final Clock clock;

    public ImageUpdateCheckPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types, SecretStorePort secrets,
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
    public synchronized void checkDue() {
        ImageUpdateSettings current = settings.load();
        if (!current.enabled()) {
            return;
        }
        Instant now = clock.instant();
        List<ServiceImage> due = new ServiceImages(types, new LlmServiceConfigs(secrets)).of(repository.findAll(), devices.devices()).stream()
                .filter(image -> isDue(image, current, now)).toList();
        new ImageUpdateChecks(credentialedRegistry(), checks, clock).run(due);
    }

    @Override
    public List<ImageUpdateProblem> problems() {
        return repository.findAll().stream().flatMap(service -> problemOf(service).stream()).toList();
    }

    private boolean isDue(ServiceImage image, ImageUpdateSettings current, Instant now) {
        return checks.find(image.service().id()).map(check -> check.isDue(image.repository(), current, now)).orElse(true);
    }

    private Optional<ImageUpdateProblem> problemOf(LlmService service) {
        return checks.find(service.id()).flatMap(ImageUpdateCheck::failure)
                .map(failure -> new ImageUpdateProblem(service.id(), service.name(), failure.reason(), failure.at(), failure.retryAt(),
                        failure.credentialRejected()));
    }

    private CredentialedRegistry credentialedRegistry() {
        return new CredentialedRegistry(registry, credentials);
    }
}
