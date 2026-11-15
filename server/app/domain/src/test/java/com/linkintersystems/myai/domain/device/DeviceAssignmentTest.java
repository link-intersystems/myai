package com.linkintersystems.myai.domain.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.groups.Tuple.tuple;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DeviceAssignmentTest {

    private final LlmDevice gpu0 = gpu("0000:03:00.0");
    private final LlmDevice gpu1 = gpu("0000:07:00.0");

    @Test
    void marksAssignedDevicesThatAreNoLongerFoundAsMissing() {
        DeviceAssignment assignment = new DeviceAssignment(Set.of(gpu0.id(), gpu1.id()));

        List<AssignedDevice> resolved = assignment.resolveAgainst(List.of(gpu0));

        assertThat(resolved).extracting(AssignedDevice::id, AssignedDevice::isMissing)
                .containsExactly(tuple(gpu0.id(), false),
                        tuple(gpu1.id(), true));
        assertThat(assignment.hasMissingDevices(List.of(gpu0))).isTrue();
        assertThat(assignment.hasMissingDevices(List.of(gpu0, gpu1))).isFalse();
    }

    @Test
    void includesOnlyTheAssignedDevices() {
        DeviceAssignment assignment = new DeviceAssignment(Set.of(gpu0.id()));

        assertThat(assignment.includes(gpu0.id())).isTrue();
        assertThat(assignment.includes(gpu1.id())).isFalse();
    }

    @Test
    void namesTheDevicesTwoAssignmentsShare() {
        DeviceAssignment both = new DeviceAssignment(Set.of(gpu0.id(), gpu1.id(), LlmDeviceId.CPU));

        assertThat(both.sharedWith(new DeviceAssignment(Set.of(gpu1.id(), LlmDeviceId.CPU))))
                .containsExactly(gpu1.id(), LlmDeviceId.CPU);
        assertThat(new DeviceAssignment(Set.of(gpu0.id())).sharedWith(new DeviceAssignment(Set.of(gpu1.id())))).isEmpty();
    }

    @Test
    void rejectsAGpuIdForTheCpuKind() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.DISCRETE_GPU, "x", List.of()));
    }

    private LlmDevice gpu(String slot) {
        return new LlmDevice(new LlmDeviceId(slot), LlmDeviceKind.DISCRETE_GPU, "R9700", List.of("/dev/dri/renderD128"));
    }
}
