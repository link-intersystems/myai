package com.linkintersystems.myai.application.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.application.user.PasswordChange;
import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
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
import com.linkintersystems.myai.domain.user.PasswordHash;
import com.linkintersystems.myai.domain.user.RememberedLogin;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import com.linkintersystems.myai.port.in.backup.BackupDisabledException;
import com.linkintersystems.myai.port.in.backup.BackupRejectedException;
import com.linkintersystems.myai.port.in.backup.BackupRestore;
import com.linkintersystems.myai.port.in.backup.BackupRestore.Restored;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.backup.BackupCodecPortMock;
import com.linkintersystems.myai.port.out.backup.BackupSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPortMock;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
import com.linkintersystems.myai.port.out.user.InitialPasswordPortMock;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPortMock;
import com.linkintersystems.myai.port.out.user.UserRepositoryPortMock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BackupPortImplementorComponentTest {

    private final LlmServiceRepositoryPortMock services = new LlmServiceRepositoryPortMock();
    private final SecretStorePortMock secrets = new SecretStorePortMock();
    private final RouterSettingsRepositoryPortMock routing = new RouterSettingsRepositoryPortMock();
    private final BackupCodecPortMock codec = new BackupCodecPortMock();
    private final BackupSettingsRepositoryPortMock settings = new BackupSettingsRepositoryPortMock();
    private final UserRepositoryPortMock users = new UserRepositoryPortMock();
    private final RememberedLoginRepositoryPortMock rememberedLogins = new RememberedLoginRepositoryPortMock();
    private final InitialPasswordPortMock initialPassword = new InitialPasswordPortMock();
    private final ExternalServiceActivationRepositoryPortMock activations = new ExternalServiceActivationRepositoryPortMock();
    private final LlmProfileRepositoryPortMock profiles = new LlmProfileRepositoryPortMock();
    private final RunningSwitch switcher = new RunningSwitch();
    private final BackupPortImplementor backup = new BackupPortImplementor(services, secrets, routing, codec, settings, users,
            new PasswordChange(rememberedLogins, initialPassword), activations, profiles, switcher);
    private final AuthenticatedUser acting = new AuthenticatedUser("root", true);

    private final LlmService ollama = service("s1", "Ollama", Map.of("context", "4096"));
    private final RoutingStrategyConfig passthrough = strategy("r1", "Passthrough", Map.of("service", "s1"))
            .answeringIn(RouterApiMode.ANTHROPIC);

    @Test
    void exportsServicesAndRoutingWithoutSecretsUnlessAsked() {
        store();

        assertThat(codec.decode(backup.export(false)).secrets()).isEmpty();
        assertThat(codec.decode(backup.export(true))).satisfies(exported -> {
            assertThat(exported.services()).containsExactly(ollama);
            assertThat(exported.secrets()).containsEntry(ollama.id(), Map.of("token", "s3cret"));
            assertThat(exported.routing().active()).contains(passthrough);
        });
    }

    @Test
    void restoresIntoAnEmptyMyaiAddingEverythingAndActivatingTheStrategy() {
        store();
        String exported = backup.export(true);
        clear();

        BackupRestore restored = backup.restore(exported, acting);

        assertThat(restored).isEqualTo(new BackupRestore(new Restored(1, 0), new Restored(1, 0), new Restored(0, 0), List.of(), false,
                true));
        assertThat(services.find(ollama.id())).contains(ollama);
        assertThat(secrets.secretsOf(ollama.id())).containsEntry("token", "s3cret");
        assertThat(routing.load().active()).contains(passthrough);
    }

    @Test
    void replacesItemsWithTheSameIdKeepsOthersAndKeepsSecretsTheBackupDoesNotHave() {
        store();
        String exported = backup.export(false);
        LlmService other = service("s2", "Strata", Map.of());
        services.save(ollama.configured(new LlmServiceName("Ollama changed"), Map.of("context", "1"), ollama.devices()));
        services.save(other);
        routing.save(routing.load().with(passthrough.configured(new RoutingStrategyName("Changed"), Map.of())).deactivated());

        BackupRestore restored = backup.restore(exported, acting);

        assertThat(restored).isEqualTo(new BackupRestore(new Restored(0, 1), new Restored(0, 1), new Restored(0, 0), List.of(), false,
                false));
        assertThat(services.findAll()).containsExactlyInAnyOrder(ollama, other);
        assertThat(secrets.secretsOf(ollama.id())).containsEntry("token", "s3cret");
        assertThat(routing.load().active()).contains(passthrough);
    }

    @Test
    void exportsAndRestoresWhichExternalServicesAreInactive() {
        LlmService remote = service("s2", "Remote", Map.of());
        LlmService other = service("s3", "Other", Map.of());
        services.save(remote);
        services.save(other);
        activations.save(InactiveExternalServices.NONE.deactivated(remote.id()));
        String exported = backup.export(false);
        activations.save(InactiveExternalServices.NONE.deactivated(other.id()));

        backup.restore(exported, acting);

        assertThat(codec.decode(exported).inactiveExternalServices().services()).containsExactly(remote.id());
        assertThat(activations.load().isActive(remote.id())).isFalse();
        assertThat(activations.load().isActive(other.id())).as("listed in the backup as active").isTrue();
    }

    @Test
    void importsNothingWhenNamesWouldClashOrTheFileIsNoBackup() {
        store();
        String exported = backup.export(false);
        clear();
        services.save(service("s9", "ollama", Map.of()));

        assertThatThrownBy(() -> backup.restore(exported, acting)).isInstanceOf(BackupRejectedException.class).hasMessageContaining("Ollama");
        assertThat(services.findAll()).extracting(LlmService::id).containsExactly(new LlmServiceId("s9"));
        assertThat(routing.load().strategies()).isEmpty();
        assertThatThrownBy(() -> backup.restore("{}", acting)).isInstanceOf(BackupRejectedException.class);
    }

    @Test
    void restoresLlmProfilesWithTheirMembersIntoAnEmptyMyaiWithoutAnActiveOne() {
        store();
        LlmProfile coding = profile("p1", "Coding", Set.of(ollama.id()), Optional.of(passthrough.id()));
        LlmProfile empty = profile("p2", "Empty", Set.of(), Optional.empty());
        profiles.save(new LlmProfiles(List.of(coding, empty), Optional.of(coding.id()), true));
        String exported = backup.export(false);
        clear();
        profiles.save(LlmProfiles.NONE);

        backup.restore(exported, acting);

        assertThat(codec.decode(exported).profiles()).containsExactly(coding, empty);
        assertThat(profiles.load().profiles()).containsExactly(coding, empty);
        assertThat(profiles.load().activeProfile()).isEmpty();
    }

    @Test
    void replacesLlmProfilesWithTheSameIdKeepsOthersAndEndsTheActiveOne() {
        store();
        LlmProfile coding = profile("p1", "Coding", Set.of(ollama.id()), Optional.of(passthrough.id()));
        LlmProfile other = profile("p2", "Other", Set.of(), Optional.empty());
        profiles.save(new LlmProfiles(List.of(coding), Optional.empty(), true));
        String exported = backup.export(false);
        profiles.save(new LlmProfiles(List.of(profile("p1", "Changed", Set.of(), Optional.empty()), other), Optional.of(other.id()),
                true));

        backup.restore(exported, acting);

        assertThat(profiles.load().profiles()).containsExactly(coding, other);
        assertThat(profiles.load().activeProfile()).isEmpty();
    }

    @Test
    void keepsLlmProfilesSwitchedOff() {
        store();
        profiles.save(new LlmProfiles(List.of(profile("p1", "Coding", Set.of(), Optional.empty())), Optional.empty(), true));
        String exported = backup.export(false);
        profiles.save(new LlmProfiles(List.of(), Optional.empty(), false));

        backup.restore(exported, acting);

        assertThat(profiles.load().enabled()).isFalse();
        assertThat(profiles.load().profiles()).extracting(LlmProfile::name).containsExactly(new LlmProfileName("Coding"));
    }

    @Test
    void dropsLlmProfileReferencesToServicesAndStrategiesMissingFromTheFile() {
        LlmService remote = service("s2", "Remote", Map.of());
        LlmProfile coding = profile("p1", "Coding", Set.of(ollama.id(), remote.id()),
                Optional.of(new RoutingStrategyId("r7")));
        String file = codec.encode(new Backup(List.of(ollama), Map.of(), RouterSettings.NONE, List.of(), InactiveExternalServices.NONE,
                List.of(coding)));
        services.save(remote);
        routing.save(RouterSettings.NONE.with(strategy("r7", "Kept", Map.of())));

        backup.restore(file, acting);

        assertThat(profiles.load().profiles()).containsExactly(profile("p1", "Coding", Set.of(ollama.id()), Optional.empty()));
    }

    @Test
    void importsNothingWhenLlmProfileNamesWouldClash() {
        store();
        profiles.save(new LlmProfiles(List.of(profile("p1", "Coding", Set.of(), Optional.empty())), Optional.empty(), true));
        String exported = backup.export(false);
        clear();
        LlmProfile clashing = profile("p9", "coding", Set.of(), Optional.empty());
        profiles.save(new LlmProfiles(List.of(clashing), Optional.of(clashing.id()), true));

        assertThatThrownBy(() -> backup.restore(exported, acting)).isInstanceOf(BackupRejectedException.class)
                .hasMessageContaining("Coding");
        assertThat(services.findAll()).isEmpty();
        assertThat(profiles.load()).isEqualTo(new LlmProfiles(List.of(clashing), Optional.of(clashing.id()), true));
    }

    @Test
    void exportsUsersAndTheirHashesOnlyWithSecrets() {
        users.save(user("ada", UserRole.USER, "hash-ada"));

        assertThat(codec.decode(backup.export(false)).users()).singleElement().satisfies(exported -> {
            assertThat(exported.name()).isEqualTo(new UserName("ada"));
            assertThat(exported.password()).isEmpty();
        });
        assertThat(codec.decode(backup.export(true)).users()).singleElement()
                .satisfies(exported -> assertThat(exported.password()).contains(new PasswordHash("hash-ada")));
    }

    @Test
    void restoresUsersByNameKeepsTheActingOneAndLeavesNewOnesWithoutAHashWithoutPassword() {
        users.save(user("ada", UserRole.USER, "hash-ada"));
        users.save(user("root", UserRole.ADMIN, "hash-root"));
        String withHashes = backup.export(true);
        String withoutHashes = backup.export(false);
        users.delete(new UserName("ada"));
        users.save(user("root", UserRole.ADMIN, "hash-root-new"));
        rememberedLogins.save(new RememberedLogin("token", new UserName("ada"), Instant.MAX));

        BackupRestore first = backup.restore(withoutHashes, acting);

        assertThat(first.users()).isEqualTo(new Restored(1, 0));
        assertThat(first.usersWithoutPassword()).containsExactly("ada");
        assertThat(first.actingUserKept()).isTrue();
        assertThat(users.find(new UserName("ada")).orElseThrow().password().isUnset()).isTrue();
        assertThat(users.find(new UserName("root")).orElseThrow().password()).isEqualTo(new PasswordHash("hash-root-new"));

        BackupRestore second = backup.restore(withHashes, acting);

        assertThat(second.users()).isEqualTo(new Restored(0, 1));
        assertThat(second.usersWithoutPassword()).isEmpty();
        assertThat(users.find(new UserName("ada")).orElseThrow().password()).isEqualTo(new PasswordHash("hash-ada"));
        assertThat(rememberedLogins.find("token")).as("ended by the new password").isEmpty();
    }

    @Test
    void refusesBothWhileSwitchedOff() {
        backup.enable(false);

        assertThat(backup.enabled()).isFalse();
        assertThatThrownBy(() -> backup.export(false)).isInstanceOf(BackupDisabledException.class);
        assertThatThrownBy(() -> backup.restore("backup-1", acting)).isInstanceOf(BackupDisabledException.class);
    }

    @Test
    void refusesAnImportWhileAnLlmProfileSwitchRuns() {
        store();
        String exported = backup.export(true);
        clear();
        switcher.startTo("Coding");

        assertThatThrownBy(() -> backup.restore(exported, acting)).isInstanceOf(SwitchInProgressException.class)
                .hasMessage("A switch to the LLM profile Coding is in progress");
        assertThat(services.find(ollama.id())).isEmpty();
    }

    private User user(String name, UserRole role, String hash) {
        return new User(new UserName(name), new PasswordHash(hash), role, UserStatus.ACTIVE, Optional.empty());
    }

    private void store() {
        services.save(ollama);
        secrets.replace(ollama.id(), Map.of("token", "s3cret"));
        routing.save(new RouterSettings(Optional.of(passthrough.id()), List.of(passthrough)));
    }

    private void clear() {
        services.delete(ollama.id());
        secrets.delete(ollama.id());
        routing.save(RouterSettings.NONE);
    }

    private LlmService service(String id, String name, Map<String, String> serviceSettings) {
        return new LlmService(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("fake"), serviceSettings,
                new DeviceAssignment(Set.of()));
    }

    private LlmProfile profile(String id, String name, Set<LlmServiceId> members, Optional<RoutingStrategyId> strategy) {
        return new LlmProfile(new LlmProfileId(id), new LlmProfileName(name), members, strategy);
    }

    private RoutingStrategyConfig strategy(String id, String name, Map<String, String> strategySettings) {
        return new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(name),
                new RoutingStrategyTypeId("passthrough"), strategySettings);
    }
}
