package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.application.user.PasswordChange;
import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.backup.BackupUser;
import com.linkintersystems.myai.domain.backup.UnreadableBackupException;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.in.backup.BackupDisabledException;
import com.linkintersystems.myai.port.in.backup.BackupPort;
import com.linkintersystems.myai.port.in.backup.BackupRejectedException;
import com.linkintersystems.myai.port.in.backup.BackupRestore;
import com.linkintersystems.myai.port.in.backup.BackupRestore.Restored;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.backup.BackupCodecPort;
import com.linkintersystems.myai.port.out.backup.BackupSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public final class BackupPortImplementor implements BackupPort {

    private final LlmServiceRepositoryPort services;
    private final SecretStorePort secrets;
    private final RouterSettingsRepositoryPort routing;
    private final BackupCodecPort codec;
    private final BackupSettingsRepositoryPort settings;
    private final UserRepositoryPort users;
    private final PasswordChange passwordChange;
    private final ExternalServiceActivationRepositoryPort activations;
    private final LlmProfileRepositoryPort profiles;
    private final SwitchLlmProfilePort switcher;

    public BackupPortImplementor(LlmServiceRepositoryPort services, SecretStorePort secrets, RouterSettingsRepositoryPort routing,
            BackupCodecPort codec, BackupSettingsRepositoryPort settings, UserRepositoryPort users, PasswordChange passwordChange,
            ExternalServiceActivationRepositoryPort activations, LlmProfileRepositoryPort profiles, SwitchLlmProfilePort switcher) {
        this.services = Objects.requireNonNull(services, "services");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.routing = Objects.requireNonNull(routing, "routing");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.users = Objects.requireNonNull(users, "users");
        this.passwordChange = Objects.requireNonNull(passwordChange, "passwordChange");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.switcher = Objects.requireNonNull(switcher, "switcher");
    }

    @Override
    public boolean enabled() {
        return settings.enabled();
    }

    @Override
    public void enable(boolean enabled) {
        settings.save(enabled);
    }

    @Override
    public synchronized String export(boolean includeSecrets) {
        requireEnabled();
        List<LlmService> all = services.findAll();
        return codec.encode(new Backup(all, includeSecrets ? secretsOf(all) : Map.of(), routing.load(),
                users.findAll().stream().map(user -> BackupUser.of(user, includeSecrets)).toList(), inactiveOf(all),
                profiles.load().profiles()));
    }

    @Override
    public synchronized BackupRestore restore(String content, AuthenticatedUser acting) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(acting, "acting");
        requireEnabled();
        requireNoSwitchInProgress();
        Backup backup = decoded(content);
        RouterSettings restoredRouting = new RestoredRouting(routing.load()).with(backup.routing());
        new BackupNames(services.findAll(), restoredRouting, profiles.load().profiles()).requireUniqueAfter(backup);
        int replacedServices = (int) backup.services().stream().filter(service -> services.find(service.id()).isPresent()).count();
        int replacedStrategies = (int) backup.strategies().stream().map(RoutingStrategyConfig::id)
                .filter(id -> routing.load().find(id).isPresent()).count();
        backup.services().forEach(services::save);
        backup.secrets().forEach(secrets::replace);
        routing.save(restoredRouting);
        activations.save(restoredActivations(backup));
        profiles.save(new RestoredProfiles(profiles.load()).with(backup));
        RestoredUsers.Result restoredUsers = new RestoredUsers(users, passwordChange, new UserName(acting.name()))
                .restore(backup.users());
        return new BackupRestore(new Restored(backup.services().size() - replacedServices, replacedServices),
                new Restored(backup.strategies().size() - replacedStrategies, replacedStrategies), restoredUsers.counts(),
                restoredUsers.withoutPassword(), restoredUsers.actingKept(), backup.hasSecrets());
    }

    private Backup decoded(String content) {
        try {
            return codec.decode(content);
        } catch (UnreadableBackupException e) {
            throw new BackupRejectedException("The file is no readable myai backup: " + e.getMessage(), e);
        }
    }

    private InactiveExternalServices inactiveOf(List<LlmService> all) {
        InactiveExternalServices inactive = activations.load();
        return new InactiveExternalServices(all.stream().map(LlmService::id).filter(id -> !inactive.isActive(id)).collect(Collectors.toSet()));
    }

    private InactiveExternalServices restoredActivations(Backup backup) {
        InactiveExternalServices restored = activations.load();
        for (LlmService service : backup.services()) {
            restored = backup.inactiveExternalServices().isActive(service.id()) ? restored.activated(service.id())
                    : restored.deactivated(service.id());
        }
        return restored;
    }

    private Map<LlmServiceId, Map<String, String>> secretsOf(List<LlmService> all) {
        Map<LlmServiceId, Map<String, String>> stored = new LinkedHashMap<>();
        all.forEach(service -> {
            Map<String, String> serviceSecrets = secrets.secretsOf(service.id());
            if (!serviceSecrets.isEmpty()) {
                stored.put(service.id(), serviceSecrets);
            }
        });
        return stored;
    }

    private void requireNoSwitchInProgress() {
        switcher.inProgress().ifPresent(running -> {
            throw new SwitchInProgressException(running.profileName());
        });
    }

    private void requireEnabled() {
        if (!settings.enabled()) {
            throw new BackupDisabledException();
        }
    }
}
