package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ListLlmServicesPortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();

    @Test
    void listsServicesByNameWithTheirTypeAndMissingDevices() {
        fixture.createService("strata");
        LlmServiceId ollama = fixture.createService("Ollama");
        fixture.edit().submit(ollama, new LlmServiceChanges(new LlmServiceName("Ollama"), Set.of(fixture.gpu1.id()),
                Map.of("context", List.of("4096"))));
        fixture.discovery.remove(fixture.gpu1);

        assertThat(fixture.list().services())
                .extracting(summary -> summary.name().value(), LlmServiceSummary::missingDevices)
                .containsExactly(tuple("Ollama", true),
                        tuple("strata", false));
    }

    @Test
    void marksServicesOfATypeNoPluginProvidesAsUnknownType() {
        fixture.createService("Ollama");
        fixture.removeFakePlugin();

        assertThat(fixture.list().services()).singleElement().satisfies(summary -> {
            assertThat(summary.isUnknownType()).isTrue();
            assertThat(summary.type()).isEqualTo(LlmServiceFixture.FAKE);
        });
    }
}
