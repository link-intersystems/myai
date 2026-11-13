package com.linkintersystems.myai.domain.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class LlmDeviceIdTest {

    @Test
    void acceptsPciSlotsAndTheCpu() {
        assertThat(new LlmDeviceId("0000:03:00.0").isCpu()).isFalse();
        assertThat(new LlmDeviceId("cpu")).isEqualTo(LlmDeviceId.CPU);
    }

    @Test
    void rejectsCardNamesAndUppercaseSlots() {
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmDeviceId("card0"));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmDeviceId("0000:0A:00.0"));
    }

    @Test
    void ordersGpusBySlotAndTheCpuLast() {
        List<LlmDeviceId> sorted = Stream.of("cpu", "0000:7a:00.0", "0000:03:00.0").map(LlmDeviceId::new).sorted().toList();

        assertThat(sorted).extracting(LlmDeviceId::value).containsExactly("0000:03:00.0", "0000:7a:00.0", "cpu");
    }
}
