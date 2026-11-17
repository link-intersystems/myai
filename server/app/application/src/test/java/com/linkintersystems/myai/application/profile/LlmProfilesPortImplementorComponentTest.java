package com.linkintersystems.myai.application.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.FakeExternalLlmServiceType;
import com.linkintersystems.myai.application.service.FakeLlmServiceType;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfileWarning;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.port.in.profile.LlmProfileDraft;
import com.linkintersystems.myai.port.in.profile.LlmProfileNameTakenException;
import com.linkintersystems.myai.port.in.profile.LlmProfileNotFoundException;
import com.linkintersystems.myai.port.in.profile.LlmProfileServiceOption;
import com.linkintersystems.myai.port.in.profile.LlmProfileStrategyOption;
import com.linkintersystems.myai.port.in.profile.LlmProfileView;
import com.linkintersystems.myai.port.in.profile.LlmProfilesView;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPortMock;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LlmProfilesPortImplementorComponentTest {

    private final LlmDeviceId slot1 = new LlmDeviceId("0000:03:00.0");
    private final LlmDeviceId slot2 = new LlmDeviceId("0000:07:00.0");
    private final LlmProfileRepositoryPortMock profiles = new LlmProfileRepositoryPortMock();
    private final LlmServiceRepositoryPortMock services = new LlmServiceRepositoryPortMock();
    private final RouterSettingsRepositoryPortMock router = new RouterSettingsRepositoryPortMock();
    private final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    private final PluginRegistry plugins = new PluginRegistry();
    private final LlmProfilesPortImplementor port = new LlmProfilesPortImplementor(profiles, services,
            new LlmServiceTypes(plugins), new ListLlmDevicesPortImplementor(discovery), router,
            new LlmProfileSwitchFixture().switcher, new RoutingStrategyTypes(plugins));

    private final LlmService ollama = managed("ollama", "Ollama", slot1);
    private final LlmService big = managed("big", "Big model", slot1, slot2);
    private final LlmService remote = new LlmService(new LlmServiceId("remote"), new LlmServiceName("Remote"),
            new LlmServiceTypeId("fake-external"), Map.of(), new DeviceAssignment(Set.of()));
    private final RoutingStrategyConfig payload = new RoutingStrategyConfig(new RoutingStrategyId("payload"),
            new RoutingStrategyName("Payload"), new RoutingStrategyTypeId("payload-based"), Map.of());

    @BeforeEach
    void setUp() {
        discovery.put(new LlmDevice(slot1, LlmDeviceKind.DISCRETE_GPU, "R9700", List.of()));
        discovery.put(new LlmDevice(slot2, LlmDeviceKind.DISCRETE_GPU, "R9700", List.of()));
        installFakePlugin();
        services.save(ollama);
        services.save(big);
        services.save(remote);
        router.save(RouterSettings.NONE.with(payload));
    }

    @Test
    void createsAProfileWithManagedAndExternalServicesAndARoutingStrategy() {
        LlmProfileId id = port.create(draft("Coding", Optional.of(payload.id()), ollama, remote));

        LlmProfileView view = port.profiles().profiles().getFirst();
        assertThat(view.id()).isEqualTo(id);
        assertThat(view.serviceNames()).isEqualTo("Ollama, Remote");
        assertThat(view.routingStrategy()).contains(new LlmProfileStrategyOption(payload.id(), payload.name()));
        assertThat(view.active()).isFalse();
        assertThat(view.warnings()).isEmpty();
    }

    @Test
    void createsAnEmptyProfileWithoutRoutingStrategy() {
        port.create(draft("Everything off", Optional.empty()));

        assertThat(port.profiles().profiles()).extracting(LlmProfileView::services, LlmProfileView::routingStrategy)
                .containsExactly(tuple(List.of(), Optional.empty()));
    }

    @Test
    void editsAndRemovesAProfile() {
        LlmProfileId id = port.create(draft("Coding", Optional.empty(), ollama));

        port.edit(id, draft("Agents", Optional.of(payload.id()), remote));

        assertThat(profiles.load().find(id)).hasValueSatisfying(profile -> {
            assertThat(profile.name()).isEqualTo(new LlmProfileName("Agents"));
            assertThat(profile.services()).containsExactly(remote.id());
            assertThat(profile.routingStrategy()).contains(payload.id());
        });
        port.remove(id);
        assertThat(port.profiles().profiles()).isEmpty();
    }

    @Test
    void listsProfilesByNameWithTheServicesAndStrategiesToChooseFrom() {
        port.create(draft("coding", Optional.empty()));
        port.create(draft("Big", Optional.empty()));

        LlmProfilesView view = port.profiles();

        assertThat(view.enabled()).isTrue();
        assertThat(view.profiles()).extracting(profile -> profile.name().value()).containsExactly("Big", "coding");
        assertThat(view.services()).extracting(option -> option.name().value(), LlmProfileServiceOption::placement)
                .containsExactly(tuple("Big model", "GPU 0, GPU 1"), tuple("Ollama", "GPU 0"), tuple("Remote", "external"));
        assertThat(view.strategies()).extracting(LlmProfileStrategyOption::name).containsExactly(payload.name());
    }

    @Test
    void rejectsATakenNameIgnoringCaseButKeepsTheOwnName() {
        LlmProfileId id = port.create(draft("Coding", Optional.empty()));

        assertThatExceptionOfType(LlmProfileNameTakenException.class).isThrownBy(() -> port.create(draft("CODING", Optional.empty())));
        port.edit(id, draft("coding", Optional.empty()));
        assertThat(profiles.load().profiles()).hasSize(1);
    }

    @Test
    void rejectsUnknownMembersAndProfiles() {
        LlmService gone = managed("gone", "Gone");

        assertThatExceptionOfType(LlmServiceNotFoundException.class).isThrownBy(() -> port.create(draft("A", Optional.empty(), gone)));
        assertThatExceptionOfType(RoutingStrategyNotFoundException.class)
                .isThrownBy(() -> port.create(draft("A", Optional.of(new RoutingStrategyId("gone")))));
        assertThatExceptionOfType(LlmProfileNotFoundException.class)
                .isThrownBy(() -> port.remove(new LlmProfileId("gone")));
        assertThatExceptionOfType(LlmProfileNotFoundException.class)
                .isThrownBy(() -> port.edit(new LlmProfileId("gone"), draft("A", Optional.empty())));
        assertThat(profiles.load().profiles()).isEmpty();
    }

    @Test
    void warnsAboutManagedMembersSharingADeviceWithoutBlockingTheSave() {
        LlmProfileDraft sharing = draft("Coding", Optional.empty(), ollama, big, remote);

        assertThat(port.warnings(sharing)).containsExactly(new LlmProfileWarning("Big model and Ollama share GPU 0"));
        port.create(sharing);
        assertThat(port.profiles().profiles().getFirst().warningText()).isEqualTo("Big model and Ollama share GPU 0");
    }

    @Test
    void warnsAboutServicesTheRoutingStrategySendsRequestsToThatAreNotInTheProfile() {
        services.save(remote.reachableAs(Optional.of(new LlmServiceUrlName("remote-llm"))));
        RoutingStrategyConfig referencing = strategy("referencing", "Model routes", FakeRoutingStrategyTypes.REFERENCING,
                "ollama,remote-llm,gone");
        router.save(router.load().with(referencing));
        LlmProfileDraft withoutRemote = draft("Coding", Optional.of(referencing.id()), ollama);

        assertThat(port.warnings(withoutRemote))
                .containsExactly(new LlmProfileWarning("Model routes sends requests to Remote, which is not in this profile"));
        port.create(withoutRemote);
        assertThat(port.profiles().profiles().getFirst().warningText())
                .isEqualTo("Model routes sends requests to Remote, which is not in this profile");
        assertThat(port.warnings(draft("Coding", Optional.of(referencing.id()), ollama, remote))).isEmpty();
    }

    @Test
    void resolvesAReferencedSegmentByServiceIdBeforeTheServicesSharingItAsUrlName() {
        LlmService shared = managed("shared", "Shared", slot2).reachableAs(Optional.of(new LlmServiceUrlName("llm")));
        LlmService byIdAlso = managed("byid", "By id", slot2).reachableAs(Optional.of(new LlmServiceUrlName("llm")));
        services.save(shared);
        services.save(byIdAlso);
        RoutingStrategyConfig referencing = strategy("referencing", "Model routes", FakeRoutingStrategyTypes.REFERENCING, "byid,llm");
        router.save(router.load().with(referencing));

        assertThat(port.warnings(draft("Coding", Optional.of(referencing.id()), shared)))
                .containsExactly(new LlmProfileWarning("Model routes sends requests to By id, which is not in this profile"));
        assertThat(port.warnings(draft("Coding", Optional.of(referencing.id()), byIdAlso))).isEmpty();
        assertThat(port.warnings(draft("Coding", Optional.of(referencing.id()))))
                .containsExactly(new LlmProfileWarning("Model routes sends requests to By id, which is not in this profile"),
                        new LlmProfileWarning("Model routes sends requests to Shared, which is not in this profile"));
    }

    @Test
    void givesNoStrategyWarningWhenTheStrategyTypeFailsToReportItsServices() {
        RoutingStrategyConfig broken = strategy("broken", "Broken", FakeRoutingStrategyTypes.BROKEN, "big");
        router.save(router.load().with(broken));
        port.create(draft("Coding", Optional.of(broken.id())));

        assertThat(port.warnings(draft("Coding", Optional.of(broken.id())))).isEmpty();
        assertThat(port.profiles().profiles().getFirst().warningText()).isEmpty();
    }

    @Test
    void givesNoStrategyWarningForAStrategyTypeThatDoesNotReportItsServicesOrIsUnknown() {
        RoutingStrategyConfig silent = strategy("silent", "Silent", FakeRoutingStrategyTypes.SILENT, "big");
        router.save(router.load().with(silent));

        assertThat(port.warnings(draft("Coding", Optional.of(silent.id())))).isEmpty();
        assertThat(port.warnings(draft("Coding", Optional.of(payload.id())))).isEmpty();
    }

    @Test
    void switchesTheFeatureOffAndOnKeepingTheProfiles() {
        port.create(draft("Coding", Optional.empty()));

        port.enable(false);

        assertThat(port.enabled()).isFalse();
        assertThat(port.profiles().profiles()).hasSize(1);
        port.enable(true);
        assertThat(port.profiles().enabled()).isTrue();
    }

    private LlmProfileDraft draft(String name, Optional<RoutingStrategyId> strategy, LlmService... members) {
        Set<LlmServiceId> ids = Arrays.stream(members).map(LlmService::id).collect(Collectors.toSet());
        return new LlmProfileDraft(new LlmProfileName(name), ids, strategy);
    }

    private RoutingStrategyConfig strategy(String id, String name, String type, String services) {
        return new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(name), new RoutingStrategyTypeId(type),
                Map.of("services", services));
    }

    private LlmService managed(String id, String name, LlmDeviceId... devices) {
        return new LlmService(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("fake"), Map.of(),
                new DeviceAssignment(Set.of(devices)));
    }

    private void installFakePlugin() {
        List<LlmServiceType> fakes = List.of(new FakeLlmServiceType(), new FakeExternalLlmServiceType());
        plugins.register(List.of(new LoadedPlugin(new PluginDescriptor(new PluginId("fake"), new PluginVersion("1.0"),
                new PluginApiVersion("1.0")), new MyaiPlugin() {
                    @Override
                    public List<LlmServiceType> llmServiceTypes() {
                        return fakes;
                    }

                    @Override
                    public List<RoutingStrategyType> routingStrategyTypes() {
                        return new FakeRoutingStrategyTypes().all();
                    }
                }, new PluginResourcesMock())));
    }
}
