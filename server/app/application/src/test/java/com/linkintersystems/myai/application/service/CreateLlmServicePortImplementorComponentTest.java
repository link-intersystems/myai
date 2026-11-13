package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.service.LlmServiceNameTakenException;
import org.junit.jupiter.api.Test;

class CreateLlmServicePortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();

    @Test
    void createsAServiceWithTheDefaultSettingsOfItsTypeAndNoDevices() {
        LlmServiceId id = fixture.createService("Ollama GPU");

        LlmService service = fixture.repository.find(id).orElseThrow();
        assertThat(service.type()).isEqualTo(LlmServiceFixture.FAKE);
        assertThat(service.settings()).containsEntry("context", "4096");
        assertThat(service.devices().devices()).isEmpty();
    }

    @Test
    void rejectsANameAnotherServiceHasIgnoringCase() {
        fixture.createService("Ollama GPU");

        assertThatThrownBy(() -> fixture.createService("ollama gpu")).isInstanceOf(LlmServiceNameTakenException.class);
    }

    @Test
    void rejectsTypesNoPluginProvides() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> fixture.create().create(new LlmServiceTypeId("strata"), new LlmServiceName("Strata")));
    }
}
