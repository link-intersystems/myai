package com.linkintersystems.myai.adapter.file;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonFileStoresSemiIntegrationTest {

    @TempDir
    private Path data;

    private final LlmServiceId id = new LlmServiceId("strata-big");

    @Test
    void storesAndReloadsServices() {
        LlmService service = new LlmService(id, new LlmServiceName("Strata big"), new LlmServiceTypeId("strata"),
                Map.of("context", "32768"), new DeviceAssignment(Set.of(new LlmDeviceId("0000:03:00.0"), LlmDeviceId.CPU)));

        new JsonLlmServiceRepositoryPortImplementor(data).save(service);

        JsonLlmServiceRepositoryPortImplementor reloaded = new JsonLlmServiceRepositoryPortImplementor(data);
        assertThat(reloaded.find(id)).contains(service);
        reloaded.delete(id);
        assertThat(reloaded.findAll()).isEmpty();
    }

    @Test
    void keepsSecretsInAnOwnerOnlyFileOutsideTheServiceFile() throws IOException {
        new JsonSecretStorePortImplementor(data).replace(id, Map.of("token", "s3cret"));

        Path secrets = data.resolve("secrets/llm-service-secrets.json");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(secrets))).isEqualTo("rw-------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(secrets.getParent()))).isEqualTo("rwx------");
        assertThat(new JsonSecretStorePortImplementor(data).secretsOf(id)).containsEntry("token", "s3cret");
        assertThat(data.resolve("llm-services.json")).doesNotExist();
    }

    @Test
    void remembersWhichServicesRun() {
        LlmServiceId other = new LlmServiceId("ollama");
        new JsonLlmServiceRunStatePortImplementor(data).markRunning(id);
        new JsonLlmServiceRunStatePortImplementor(data).markRunning(other);
        new JsonLlmServiceRunStatePortImplementor(data).markStopped(other);

        assertThat(new JsonLlmServiceRunStatePortImplementor(data).running()).containsExactly(id);
        assertThat(new JsonLlmServiceRunStatePortImplementor(data.resolve("empty")).running()).isEmpty();
    }

    @Test
    void bindsTheServicesToMyaiUnlessSwitchedOff() {
        assertThat(new JsonLlmServiceBindingSettingsPortImplementor(data).bound()).isTrue();

        new JsonLlmServiceBindingSettingsPortImplementor(data).save(false);

        assertThat(new JsonLlmServiceBindingSettingsPortImplementor(data).bound()).isFalse();
    }

    @Test
    void storesTheContainerFilesSettingsAndDefaultsWithoutAFile() {
        ContainerFilesSettings changed = new ContainerFilesSettings(false, new ReadBudget(Duration.ofSeconds(30), 2048L * 1024 * 1024),
                512 * 1024, 5000);

        assertThat(new JsonContainerFilesSettingsRepositoryPortImplementor(data).load()).isEqualTo(ContainerFilesSettings.DEFAULTS);
        new JsonContainerFilesSettingsRepositoryPortImplementor(data).save(changed);

        assertThat(new JsonContainerFilesSettingsRepositoryPortImplementor(data).load()).isEqualTo(changed);
    }

    @Test
    void storesAndReloadsTheRouterSettings() {
        RoutingStrategyConfig coding = new RoutingStrategyConfig(new RoutingStrategyId("coding"), new RoutingStrategyName("Coding"),
                new RoutingStrategyTypeId("model-based"), Map.of("default", "x"));
        RoutingStrategyConfig direct = new RoutingStrategyConfig(new RoutingStrategyId("direct"), new RoutingStrategyName("Direct"),
                new RoutingStrategyTypeId("passthrough"), Map.of());
        RouterSettings settings = RouterSettings.NONE.with(coding).with(direct).activated(coding.id());

        new JsonRouterSettingsRepositoryPortImplementor(data).save(settings);

        assertThat(new JsonRouterSettingsRepositoryPortImplementor(data).load()).isEqualTo(settings);
        assertThat(new JsonRouterSettingsRepositoryPortImplementor(data.resolve("empty")).load()).isEqualTo(RouterSettings.NONE);
    }

    @Test
    void turnsTheSettingsPerStrategyTypeOfEarlierVersionsIntoOneStrategyPerType() throws IOException {
        Files.writeString(data.resolve("router.json"), """
                {"activeStrategy": "model-based", "strategies": {"model-based": {"default": "x"}, "passthrough": {}}}""");

        RouterSettings settings = new JsonRouterSettingsRepositoryPortImplementor(data).load();

        assertThat(settings.strategies()).extracting(strategy -> strategy.name().value() + " " + strategy.type() + " "
                + strategy.settings()).containsExactlyInAnyOrder("model-based model-based {default=x}", "passthrough passthrough {}");
        assertThat(settings.active()).hasValueSatisfying(active -> assertThat(active.type().value()).isEqualTo("model-based"));
    }

    @Test
    void forgetsTheSecretsOfDeletedServices() {
        JsonSecretStorePortImplementor store = new JsonSecretStorePortImplementor(data);
        store.replace(id, Map.of("token", "s3cret"));

        store.delete(id);

        assertThat(store.secretsOf(id)).isEmpty();
    }
}
