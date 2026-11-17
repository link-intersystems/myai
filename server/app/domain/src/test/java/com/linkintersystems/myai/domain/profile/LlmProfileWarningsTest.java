package com.linkintersystems.myai.domain.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.GpuNumber;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class LlmProfileWarningsTest {

    private final LlmDeviceId slot1 = new LlmDeviceId("0000:03:00.0");
    private final LlmDeviceId slot2 = new LlmDeviceId("0000:07:00.0");
    private final LlmProfileWarnings warnings = new LlmProfileWarnings(List.of(gpu(slot1, 0), gpu(slot2, 1)));
    private final LlmService ollama = service("ollama", "Ollama GPU0", slot1);
    private final LlmService strata = service("strata", "Strata", slot2);
    private final LlmService big = service("big", "Ollama 70B", slot1, slot2);
    private final RoutingStrategyName payload = new RoutingStrategyName("Payload");

    @Test
    void warnsAboutEveryPairOfMembersThatShareADevice() {
        List<LlmProfileWarning> found = warnings.of(profile(ollama, strata, big), List.of(ollama, strata, big), Optional.empty());

        assertThat(found).extracting(LlmProfileWarning::message).containsExactly(
                "Ollama 70B and Ollama GPU0 share GPU 0",
                "Ollama 70B and Strata share GPU 1");
    }

    @Test
    void namesEverySharedDeviceAndADeviceThatIsGoneByItsAddress() {
        LlmService other = service("other", "Other", slot1, slot2);
        LlmProfileWarnings withoutDevices = new LlmProfileWarnings(List.of(gpu(slot1, 0)));

        assertThat(withoutDevices.of(profile(big, other), List.of(big, other), Optional.empty())).extracting(LlmProfileWarning::message)
                .containsExactly("Ollama 70B and Other share GPU 0, 0000:07:00.0");
    }

    @Test
    void ignoresServicesOutsideTheProfileUnmanagedServicesAndMembersSharingNoDevice() {
        assertThat(warnings.of(profile(ollama), List.of(ollama, big), Optional.empty())).isEmpty();
        assertThat(warnings.of(profile(ollama, big), List.of(ollama), Optional.empty())).isEmpty();
        assertThat(warnings.of(profile(ollama, strata), List.of(ollama, strata), Optional.empty())).isEmpty();
    }

    @Test
    void warnsAboutEveryServiceTheRoutingStrategySendsRequestsToThatIsNotInTheProfile() {
        RoutingStrategyReferences references = new RoutingStrategyReferences(payload, List.of(target(strata), target(ollama), target(big)));

        assertThat(warnings.of(profile(ollama), List.of(ollama, strata, big), Optional.of(references)))
                .extracting(LlmProfileWarning::message).containsExactly(
                        "Payload sends requests to Ollama 70B, which is not in this profile",
                        "Payload sends requests to Strata, which is not in this profile");
    }

    @Test
    void listsDeviceConflictsBeforeServicesOutsideTheProfile() {
        RoutingStrategyReferences references = new RoutingStrategyReferences(payload, List.of(target(strata)));

        assertThat(warnings.of(profile(ollama, big), List.of(ollama, big), Optional.of(references)))
                .extracting(LlmProfileWarning::message).containsExactly(
                        "Ollama 70B and Ollama GPU0 share GPU 0",
                        "Payload sends requests to Strata, which is not in this profile");
    }

    @Test
    void acceptsAnyMemberOfServicesSharingAReferencedUrlName() {
        LlmService recreated = ollama.reachableAs(Optional.of(new LlmServiceUrlName("ollama")));
        LlmService old = service("old", "Old Ollama", slot1).reachableAs(Optional.of(new LlmServiceUrlName("ollama")));
        RoutingStrategyReferences references = new RoutingStrategyReferences(payload, List.of(target(recreated, old)));

        assertThat(warnings.of(profile(recreated), List.of(recreated, old), Optional.of(references))).isEmpty();
        assertThat(warnings.of(profile(), List.of(recreated, old), Optional.of(references)))
                .extracting(LlmProfileWarning::message).containsExactly(
                        "Payload sends requests to Old Ollama, which is not in this profile",
                        "Payload sends requests to Ollama GPU0, which is not in this profile");
    }

    @Test
    void givesNoStrategyWarningWithoutReferencesOrWhenEveryReferencedServiceIsInTheProfile() {
        assertThat(warnings.of(profile(strata), List.of(strata), Optional.empty())).isEmpty();
        assertThat(warnings.of(profile(strata), List.of(strata),
                Optional.of(new RoutingStrategyReferences(payload, List.of(target(strata)))))).isEmpty();
    }

    @Test
    void warnsOnceAboutAServiceThatSeveralTargetsReach() {
        RoutingStrategyReferences references = new RoutingStrategyReferences(payload, List.of(target(strata), target(strata, big)));

        assertThat(warnings.of(profile(ollama), List.of(ollama, strata, big), Optional.of(references)))
                .extracting(LlmProfileWarning::message).containsExactly(
                        "Payload sends requests to Ollama 70B, which is not in this profile",
                        "Payload sends requests to Strata, which is not in this profile");
    }

    private RoutingTarget target(LlmService... services) {
        return new RoutingTarget(List.of(services));
    }

    private LlmProfile profile(LlmService... members) {
        Set<LlmServiceId> services = Arrays.stream(members).map(LlmService::id).collect(Collectors.toSet());
        return new LlmProfile(new LlmProfileId("profile"), new LlmProfileName("Profile"), services, Optional.empty());
    }

    private LlmService service(String id, String name, LlmDeviceId... devices) {
        return new LlmService(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("ollama-rocm"), Map.of(),
                new DeviceAssignment(Set.of(devices)));
    }

    private LlmDevice gpu(LlmDeviceId id, int number) {
        return new LlmDevice(id, LlmDeviceKind.DISCRETE_GPU, "R9700", List.of()).withGpuNumber(new GpuNumber(number));
    }
}
