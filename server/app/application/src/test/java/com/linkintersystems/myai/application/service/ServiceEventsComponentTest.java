package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.PanelActionOutcome;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ServiceEventsComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();

    @Test
    void tellsTheServiceTypeAboutTheLifeOfItsServices() {
        LlmServiceId id = fixture.createService("Ollama");
        fixture.edit().submit(id, new LlmServiceChanges(new LlmServiceName("Ollama"), Set.of(),
                Map.of("context", List.of("8192")), Optional.empty(), Optional.empty(), Optional.empty()));

        fixture.lifecycle().start(id, ConflictResolution.ASK);
        fixture.lifecycle().stop(id);
        fixture.lifecycle().stop(id);
        fixture.remove().remove(id);

        assertThat(fixture.fake.events()).containsExactly("created Ollama", "changed Ollama remembered=", "started Ollama",
                "ready Ollama", "stopped Ollama", "removed Ollama");
    }

    @Test
    void tellsNothingAboutReadinessWhileTheServiceDoesNotAnswer() {
        LlmServiceId id = fixture.createService("Ollama");
        fixture.readiness.silence(URI.create("http://c1:8000"));

        fixture.lifecycle().start(id, ConflictResolution.ASK);

        assertThat(fixture.fake.events()).containsExactly("created Ollama", "started Ollama");
    }

    @Test
    void savesTheSettingsAPanelActionChangesAndTellsTheServiceType() {
        LlmServiceId id = fixture.createService("Ollama");
        fixture.lifecycle().start(id, ConflictResolution.ASK);

        PanelActionOutcome outcome = fixture.panel().act(id, "remember", Map.of("model", List.of("qwen3")));

        assertThat(outcome).isEqualTo(new PanelActionOutcome(true, "remembered qwen3"));
        assertThat(fixture.repository.find(id).orElseThrow().settings()).containsEntry("remembered", "qwen3").containsEntry("context", "4096");
        assertThat(fixture.fake.events()).contains("changed Ollama remembered=qwen3");
    }
}
