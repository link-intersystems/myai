package com.linkintersystems.myai.domain.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.groups.Tuple.tuple;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GpuNumberingTest {

    private final LlmDevice gpu0 = new LlmDevice(new LlmDeviceId("0000:03:00.0"), LlmDeviceKind.DISCRETE_GPU, "R9700", List.of());
    private final LlmDevice integrated = new LlmDevice(new LlmDeviceId("0000:7c:00.0"), LlmDeviceKind.INTEGRATED_GPU, "Radeon", List.of());
    private final LlmDevice gpu1 = new LlmDevice(new LlmDeviceId("0000:07:00.0"), LlmDeviceKind.DISCRETE_GPU, "R9700", List.of());
    private final LlmDevice cpu = new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, "Ryzen", List.of());

    @Test
    void numbersEveryGpuFromZeroInTheOrderOfItsPciAddress() {
        List<LlmDevice> numbered = new GpuNumbering().numbered(List.of(cpu, integrated, gpu1, gpu0));

        assertThat(numbered).extracting(LlmDevice::id, LlmDevice::gpuNumber).containsExactly(
                tuple(gpu0.id(), Optional.of(new GpuNumber(0))),
                tuple(gpu1.id(), Optional.of(new GpuNumber(1))),
                tuple(integrated.id(), Optional.of(new GpuNumber(2))),
                tuple(LlmDeviceId.CPU, Optional.empty()));
    }

    @Test
    void labelsAGpuWithItsNumberAndTheCpuAsCpu() {
        List<LlmDevice> numbered = new GpuNumbering().numbered(List.of(cpu, gpu0));

        assertThat(numbered).extracting(LlmDevice::label).containsExactly("GPU 0", "CPU");
    }

    @Test
    void givesTheCpuNoGpuNumber() {
        assertThatIllegalArgumentException().isThrownBy(() -> cpu.withGpuNumber(new GpuNumber(0)));
        assertThatIllegalArgumentException().isThrownBy(() -> new GpuNumber(-1));
    }
}
