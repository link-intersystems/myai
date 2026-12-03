package com.linkintersystems.myai.adapter.json;

import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.backup.BackupUser;
import com.linkintersystems.myai.domain.backup.UnreadableBackupException;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.domain.service.WebInterfaceSelection;
import com.linkintersystems.myai.domain.user.ApiTokenHash;
import com.linkintersystems.myai.domain.user.PasswordHash;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

record BackupDocument(String format, int version, List<Service> services, Map<String, Map<String, String>> secrets, Routing routing,
        List<Account> users, List<String> inactiveExternalServices, List<Profile> profiles) {

    private static final String FORMAT = "myai-backup";
    private static final int VERSION = 1;

    BackupDocument(Backup backup) {
        this(FORMAT, VERSION, backup.services().stream().map(Service::new).toList(), secretsOf(backup), new Routing(backup.routing()),
                backup.users().stream().map(Account::new).toList(),
                backup.inactiveExternalServices().services().stream().map(LlmServiceId::value).sorted().toList(),
                backup.profiles().stream().map(Profile::new).toList());
    }

    Backup toDomain() {
        if (!FORMAT.equals(format) || version != VERSION) {
            throw new UnreadableBackupException("expected format " + FORMAT + " version " + VERSION);
        }
        Map<LlmServiceId, Map<String, String>> restoredSecrets = new LinkedHashMap<>();
        Objects.requireNonNullElse(secrets, Map.<String, Map<String, String>>of())
                .forEach((id, values) -> restoredSecrets.put(new LlmServiceId(id), values));
        return new Backup(Objects.requireNonNullElse(services, List.<Service>of()).stream().map(Service::toDomain).toList(),
                restoredSecrets, Objects.requireNonNullElse(routing, new Routing(null, List.of())).toDomain(),
                Objects.requireNonNullElse(users, List.<Account>of()).stream().map(Account::toDomain).toList(),
                new InactiveExternalServices(Objects.requireNonNullElse(inactiveExternalServices, List.<String>of()).stream()
                        .map(LlmServiceId::new).collect(Collectors.toSet())),
                Objects.requireNonNullElse(profiles, List.<Profile>of()).stream().map(Profile::toDomain).toList());
    }

    private static Map<String, Map<String, String>> secretsOf(Backup backup) {
        Map<String, Map<String, String>> written = new LinkedHashMap<>();
        backup.secrets().forEach((id, values) -> written.put(id.value(), values));
        return written;
    }

    record Service(String id, String name, String type, Map<String, String> settings, List<String> devices,
            List<String> webInterfaces, String urlName) {

        Service(LlmService service) {
            this(service.id().value(), service.name().value(), service.type().value(), service.settings(),
                    service.devices().devices().stream().map(LlmDeviceId::value).sorted().toList(),
                    service.webInterfaces().chosen().map(names -> names.stream().map(WebInterfaceName::value).sorted().toList())
                            .orElse(null),
                    service.urlName().map(LlmServiceUrlName::value).orElse(null));
        }

        LlmService toDomain() {
            return new LlmService(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId(type),
                    Objects.requireNonNullElse(settings, Map.of()),
                    new DeviceAssignment(Objects.requireNonNullElse(devices, List.<String>of()).stream().map(LlmDeviceId::new)
                            .collect(Collectors.toSet())),
                    webInterfaces == null ? WebInterfaceSelection.DEFAULTS
                            : new WebInterfaceSelection(webInterfaces.stream().map(WebInterfaceName::new).collect(Collectors.toSet())),
                    Optional.ofNullable(urlName).map(LlmServiceUrlName::new));
        }
    }

    record Routing(String active, List<Strategy> strategies) {

        Routing(RouterSettings settings) {
            this(settings.activeStrategy().map(RoutingStrategyId::value).orElse(null),
                    settings.strategies().stream().map(Strategy::new).toList());
        }

        RouterSettings toDomain() {
            return new RouterSettings(Optional.ofNullable(active).map(RoutingStrategyId::new),
                    Objects.requireNonNullElse(strategies, List.<Strategy>of()).stream().map(Strategy::toDomain).toList());
        }
    }

    record Account(String name, String role, String status, String passwordHash, String apiTokenHash) {

        Account(BackupUser user) {
            this(user.name().value(), user.role().name(), user.status().name(), user.password().map(PasswordHash::value).orElse(null),
                    user.apiToken().map(ApiTokenHash::value).orElse(null));
        }

        BackupUser toDomain() {
            return new BackupUser(new UserName(name), UserRole.valueOf(role), UserStatus.valueOf(status),
                    Optional.ofNullable(passwordHash).map(PasswordHash::new), Optional.ofNullable(apiTokenHash).map(ApiTokenHash::new));
        }
    }

    record Strategy(String id, String name, String type, Map<String, String> settings, String apiMode, String effort) {

        Strategy(RoutingStrategyConfig strategy) {
            this(strategy.id().value(), strategy.name().value(), strategy.type().value(), strategy.settings(), strategy.apiMode().name(),
                    strategy.effort().name());
        }

        RoutingStrategyConfig toDomain() {
            return new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(name), new RoutingStrategyTypeId(type),
                    Objects.requireNonNullElse(settings, Map.of()), restoredApiMode(), restoredEffort());
        }

        private EffortOverride restoredEffort() {
            return effort == null ? EffortOverride.NONE : EffortOverride.valueOf(effort);
        }

        private RouterApiMode restoredApiMode() {
            return apiMode == null ? RouterApiMode.OPENAI : RouterApiMode.valueOf(apiMode);
        }
    }

    record Profile(String id, String name, List<String> services, String routingStrategy) {

        Profile(LlmProfile profile) {
            this(profile.id().value(), profile.name().value(), profile.services().stream().map(LlmServiceId::value).sorted().toList(),
                    profile.routingStrategy().map(RoutingStrategyId::value).orElse(null));
        }

        LlmProfile toDomain() {
            return new LlmProfile(new LlmProfileId(id), new LlmProfileName(name),
                    Objects.requireNonNullElse(services, List.<String>of()).stream().map(LlmServiceId::new).collect(Collectors.toSet()),
                    Optional.ofNullable(routingStrategy).map(RoutingStrategyId::new));
        }
    }
}
