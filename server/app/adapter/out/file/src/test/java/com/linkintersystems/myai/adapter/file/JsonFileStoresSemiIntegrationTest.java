package com.linkintersystems.myai.adapter.file;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.ImageUpdateFailure;
import com.linkintersystems.myai.domain.image.ImageUpdateSettings;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryCredentials;
import com.linkintersystems.myai.domain.registry.RegistryHost;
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
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.domain.service.WebInterfaceSelection;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
                Map.of("context", "32768"), new DeviceAssignment(Set.of(new LlmDeviceId("0000:03:00.0"), LlmDeviceId.CPU)),
                new WebInterfaceSelection(Set.of(new WebInterfaceName("web"))), Optional.of(new LlmServiceUrlName("big")));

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
    void keepsRegistryCredentialsInAnOwnerOnlyFile() throws IOException {
        RegistryCredential credential = new RegistryCredential(new RegistryHost("ghcr.io"), "octocat", new Secret("s3cret"),
                Instant.parse("2026-11-15T10:00:00Z"));

        new JsonRegistryCredentialStorePortImplementor(data).save(RegistryCredentials.NONE.with(credential));

        Path credentials = data.resolve("secrets/registry-credentials.json");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(credentials))).isEqualTo("rw-------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(credentials.getParent()))).isEqualTo("rwx------");
        assertThat(new JsonRegistryCredentialStorePortImplementor(data).load().all()).containsExactly(credential);
        assertThat(new JsonRegistryCredentialStorePortImplementor(data.resolve("empty")).load()).isEqualTo(RegistryCredentials.NONE);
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
    void remembersWhichExternalServicesAreInactive() {
        new JsonExternalServiceActivationRepositoryPortImplementor(data).save(InactiveExternalServices.NONE.deactivated(id));

        assertThat(new JsonExternalServiceActivationRepositoryPortImplementor(data).load().isActive(id)).isFalse();
        assertThat(new JsonExternalServiceActivationRepositoryPortImplementor(data.resolve("empty")).load())
                .isEqualTo(InactiveExternalServices.NONE);
    }

    @Test
    void storesAndReloadsTheLlmProfilesWithTheActiveOneAndTheFeatureSwitch() {
        LlmProfile coding = new LlmProfile(new LlmProfileId("coding"), new LlmProfileName("Coding"), Set.of(id),
                Optional.of(new RoutingStrategyId("payload")));
        LlmProfile empty = new LlmProfile(new LlmProfileId("off"), new LlmProfileName("Everything off"), Set.of(), Optional.empty());
        LlmProfiles profiles = LlmProfiles.NONE.with(coding).with(empty).activated(coding.id());

        new JsonLlmProfileRepositoryPortImplementor(data).save(profiles);

        assertThat(new JsonLlmProfileRepositoryPortImplementor(data).load()).isEqualTo(profiles);
        new JsonLlmProfileRepositoryPortImplementor(data).save(profiles.switchedOff());
        assertThat(new JsonLlmProfileRepositoryPortImplementor(data).load().enabled()).isFalse();
        assertThat(new JsonLlmProfileRepositoryPortImplementor(data.resolve("empty")).load()).isEqualTo(LlmProfiles.NONE);
    }

    @Test
    void enablesBackupUnlessSwitchedOff() {
        assertThat(new JsonBackupSettingsRepositoryPortImplementor(data).enabled()).isTrue();

        new JsonBackupSettingsRepositoryPortImplementor(data).save(false);

        assertThat(new JsonBackupSettingsRepositoryPortImplementor(data).enabled()).isFalse();
    }

    @Test
    void metersThroughputUnlessSwitchedOff() {
        assertThat(new JsonThroughputSettingsRepositoryPortImplementor(data).enabled()).isTrue();

        new JsonThroughputSettingsRepositoryPortImplementor(data).save(false);

        assertThat(new JsonThroughputSettingsRepositoryPortImplementor(data).enabled()).isFalse();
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
        RouterSettings settings = RouterSettings.NONE.with(coding.answeringIn(RouterApiMode.ANTHROPIC).overridingEffort(EffortOverride.HIGH)).with(direct).activated(coding.id());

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
        assertThat(settings.strategies()).extracting(RoutingStrategyConfig::apiMode).containsOnly(RouterApiMode.OPENAI);
        assertThat(settings.strategies()).extracting(RoutingStrategyConfig::effort).containsOnly(EffortOverride.NONE);
    }

    @Test
    void forgetsTheSecretsOfDeletedServices() {
        JsonSecretStorePortImplementor store = new JsonSecretStorePortImplementor(data);
        store.replace(id, Map.of("token", "s3cret"));

        store.delete(id);

        assertThat(store.secretsOf(id)).isEmpty();
    }

    @Test
    void storesAndReloadsImageUpdateChecksAndForgetsDeletedOnes() {
        JsonImageUpdateCheckRepositoryPortImplementor store = new JsonImageUpdateCheckRepositoryPortImplementor(data);
        Instant at = Instant.parse("2026-11-15T10:00:00Z");
        ImageUpdateCheck check = new ImageUpdateCheck(id, new ImageRepository("docker.io", "ollama/ollama"), at,
                List.of(new RegistryTag("0.13.1-rocm", Optional.of(at)), new RegistryTag("rocm", Optional.empty())),
                Map.of("rocm", new ImageDigest("sha256:abc")))
                .failed(new ImageUpdateFailure("The registry is rate-limiting requests", at.plusSeconds(60), Optional.of(at.plusSeconds(3600))));
        store.save(check);

        assertThat(new JsonImageUpdateCheckRepositoryPortImplementor(data).find(id)).contains(check);
        assertThat(store.findAll()).containsExactly(check);

        store.delete(id);

        assertThat(store.find(id)).isEmpty();
    }

    @Test
    void storesTheImageUpdateSettingsAndDefaultsWithoutAFile() {
        JsonImageUpdateSettingsRepositoryPortImplementor store = new JsonImageUpdateSettingsRepositoryPortImplementor(data);
        assertThat(store.load()).isEqualTo(ImageUpdateSettings.DEFAULTS);
        ImageUpdateSettings changed = ImageUpdateSettings.DEFAULTS.changed(false, Duration.ofHours(6), Instant.EPOCH)
                .changed(true, Duration.ofHours(6), Instant.parse("2026-11-15T10:00:00Z"));

        store.save(changed);

        assertThat(new JsonImageUpdateSettingsRepositoryPortImplementor(data).load()).isEqualTo(changed);
    }
}
