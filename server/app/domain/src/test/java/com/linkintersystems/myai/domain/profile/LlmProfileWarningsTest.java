package com.linkintersystems.myai.domain.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.GpuNumber;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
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

    @Test
    void warnsAboutEveryPairOfMembersThatShareADevice() {
        List<LlmProfileWarning> found = warnings.of(profile(ollama, strata, big), List.of(ollama, strata, big));

        assertThat(found).extracting(LlmProfileWarning::message).containsExactly(
                "Ollama 70B and Ollama GPU0 share GPU 0",
                "Ollama 70B and Strata share GPU 1");
    }

    @Test
    void namesEverySharedDeviceAndADeviceThatIsGoneByItsAddress() {
        LlmService other = service("other", "Other", slot1, slot2);
        LlmProfileWarnings withoutDevices = new LlmProfileWarnings(List.of(gpu(slot1, 0)));

        assertThat(withoutDevices.of(profile(big, other), List.of(big, other))).extracting(LlmProfileWarning::message)
                .containsExactly("Ollama 70B and Other share GPU 0, 0000:07:00.0");
    }

    @Test
    void ignoresServicesOutsideTheProfileUnmanagedServicesAndMembersSharingNoDevice() {
        assertThat(warnings.of(profile(ollama), List.of(ollama, big))).isEmpty();
        assertThat(warnings.of(profile(ollama, big), List.of(ollama))).isEmpty();
        assertThat(warnings.of(profile(ollama, strata), List.of(ollama, strata))).isEmpty();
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
