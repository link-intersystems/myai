package com.linkintersystems.myai.application.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.backup.BackupDisabledException;
import com.linkintersystems.myai.port.in.backup.BackupRejectedException;
import com.linkintersystems.myai.port.in.backup.BackupRestore;
import com.linkintersystems.myai.port.out.backup.BackupCodecPortMock;
import com.linkintersystems.myai.port.out.backup.BackupSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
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
    private final BackupPortImplementor backup = new BackupPortImplementor(services, secrets, routing, codec, settings);

    private final LlmService ollama = service("s1", "Ollama", Map.of("context", "4096"));
    private final RoutingStrategyConfig passthrough = strategy("r1", "Passthrough", Map.of("service", "s1"));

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

        BackupRestore restored = backup.restore(exported);

        assertThat(restored).isEqualTo(new BackupRestore(1, 0, 1, 0, true));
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

        BackupRestore restored = backup.restore(exported);

        assertThat(restored).isEqualTo(new BackupRestore(0, 1, 0, 1, false));
        assertThat(services.findAll()).containsExactlyInAnyOrder(ollama, other);
        assertThat(secrets.secretsOf(ollama.id())).containsEntry("token", "s3cret");
        assertThat(routing.load().active()).contains(passthrough);
    }

    @Test
    void importsNothingWhenNamesWouldClashOrTheFileIsNoBackup() {
        store();
        String exported = backup.export(false);
        clear();
        services.save(service("s9", "ollama", Map.of()));

        assertThatThrownBy(() -> backup.restore(exported)).isInstanceOf(BackupRejectedException.class).hasMessageContaining("Ollama");
        assertThat(services.findAll()).extracting(LlmService::id).containsExactly(new LlmServiceId("s9"));
        assertThat(routing.load().strategies()).isEmpty();
        assertThatThrownBy(() -> backup.restore("{}")).isInstanceOf(BackupRejectedException.class);
    }

    @Test
    void refusesBothWhileSwitchedOff() {
        backup.enable(false);

        assertThat(backup.enabled()).isFalse();
        assertThatThrownBy(() -> backup.export(false)).isInstanceOf(BackupDisabledException.class);
        assertThatThrownBy(() -> backup.restore("backup-1")).isInstanceOf(BackupDisabledException.class);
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

    private RoutingStrategyConfig strategy(String id, String name, Map<String, String> strategySettings) {
        return new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(name),
                new RoutingStrategyTypeId("passthrough"), strategySettings);
    }
}
