package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.PanelActionOutcome;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ServicePanelPortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final ServicePanelPortImplementor panels = fixture.panel();
    private final LlmServiceId ollama = fixture.createService("Ollama");

    @Test
    void rendersThePluginsPanelWithAConnectionToTheRunningContainer() {
        fixture.lifecycle().start(ollama, ConflictResolution.ASK);
        fixture.http.respond("GET", "http://c1:8000/models", 200, "qwen3");

        assertThat(panels.panel(ollama)).contains("loaded: qwen3");
    }

    @Test
    void showsThePluginsStoppedPanelWhileTheServiceIsStopped() {
        assertThat(panels.panel(ollama)).contains("stopped panel of " + ollama.value());
    }

    @Test
    void pointsToTheLogWhenTheServiceDoesNotAnswerInsteadOfFailing() {
        fixture.lifecycle().start(ollama, ConflictResolution.ASK);

        assertThat(panels.panel(ollama)).hasValueSatisfying(html -> assertThat(html)
                .contains("does not answer yet")
                .contains("<a href=\"" + ollama.value() + "#logs\">log</a>")
                .contains("<span class=\"muted\">No response for GET"));
    }

    @Test
    void runsThePluginsActionAgainstTheService() {
        fixture.lifecycle().start(ollama, ConflictResolution.ASK);
        fixture.http.respond("POST", "http://c1:8000/pull", 200, "{}");

        PanelActionOutcome outcome = panels.act(ollama, "pull", Map.of("model", List.of("qwen3")));

        assertThat(outcome).isEqualTo(new PanelActionOutcome(true, "pull qwen3"));
        assertThat(fixture.http.requests()).containsExactly("POST http://c1:8000/pull {\"model\":\"qwen3\"}");
    }

    @Test
    void runsThePluginsTaskContainerForTheService() {
        fixture.lifecycle().start(ollama, ConflictResolution.ASK);
        fixture.runtime.answerTasks(0, List.of("quantizing", "done"));

        PanelActionOutcome outcome = panels.act(ollama, "task", Map.of());

        assertThat(outcome).isEqualTo(new PanelActionOutcome(true, "quantizing,done"));
        assertThat(fixture.runtime.tasksOf(ollama)).extracting(task -> task.image()).containsExactly("busybox");
    }

    @Test
    void authenticatesWithThePluginsBearerToken() {
        fixture.edit().submit(ollama, new LlmServiceChanges(new LlmServiceName("Ollama"), Set.of(),
                Map.of("context", List.of("4096"), "token", List.of("s3cret"))));
        fixture.lifecycle().start(ollama, ConflictResolution.ASK);
        fixture.http.respond("GET", "http://c1:8000/models", 200, "qwen3");

        panels.panel(ollama);

        assertThat(fixture.http.headers()).containsExactly(Map.of("Authorization", "Bearer s3cret"));
    }

    @Test
    void connectsToTheEndpointOfAnExternalServiceIncludingItsPath() {
        LlmServiceId external = fixture.create().create(new LlmServiceTypeId("fake-external"), new LlmServiceName("Remote"));
        fixture.http.respond("GET", "https://ai.example/strata/v1/models", 200, "qwen");

        assertThat(panels.panel(external)).contains("models: qwen");
    }

    @Test
    void refusesActionsWhileTheServiceIsStopped() {
        assertThatIllegalStateException().isThrownBy(() -> panels.act(ollama, "pull", Map.of()));
    }
}
