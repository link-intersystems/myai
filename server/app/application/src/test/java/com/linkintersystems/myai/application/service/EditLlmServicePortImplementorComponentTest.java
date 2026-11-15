package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.port.in.service.DeviceChoice;
import com.linkintersystems.myai.port.in.service.EditOutcome;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.LlmServiceNotEditableException;
import com.linkintersystems.myai.port.in.service.WebInterfaceChoice;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EditLlmServicePortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final EditLlmServicePortImplementor edit = fixture.edit();
    private final LlmServiceId id = fixture.createService("Ollama GPU");

    @Test
    void showsThePluginsSettingsFragmentAndAllDevices() {
        var editor = edit.editor(id);

        assertThat(editor.settingsHtml()).isEqualTo("context=4096 token=unset devices=0");
        assertThat(editor.typeDisplayName()).isEqualTo("Fake");
        assertThat(editor.devices()).extracting(DeviceChoice::id, DeviceChoice::assigned)
                .containsExactly(tuple(fixture.gpu0.id(), false), tuple(fixture.gpu1.id(), false), tuple(LlmDeviceId.CPU, false));
    }

    @Test
    void savesNameDevicesAndThePluginsSettings() {
        EditOutcome outcome = edit.submit(id, changes("Ollama big", Set.of(fixture.gpu0.id(), fixture.gpu1.id()), "8192", ""));

        assertThat(outcome).isInstanceOf(EditOutcome.Saved.class);
        LlmService saved = fixture.repository.find(id).orElseThrow();
        assertThat(saved.name()).isEqualTo(new LlmServiceName("Ollama big"));
        assertThat(saved.settings()).containsEntry("context", "8192");
        assertThat(saved.devices().devices()).containsExactlyInAnyOrder(fixture.gpu0.id(), fixture.gpu1.id());
        assertThat(edit.editor(id).settingsHtml()).endsWith("devices=2");
    }

    @Test
    void exportsTheChosenWebInterfacesAndKeepsThemWhenTheFormDoesNotShowThem() {
        assertThat(edit.editor(id).webInterfaces()).containsExactly(new WebInterfaceChoice("ui", "UI", false),
                new WebInterfaceChoice("admin", "Admin", false));
        Map<String, List<String>> form = Map.of("context", List.of("4096"), "token", List.of(""));

        edit.submit(id, new LlmServiceChanges(new LlmServiceName("Ollama GPU"), Set.of(), form, Optional.empty(),
                Optional.of(Set.of("admin", "unknown"))));
        edit.submit(id, new LlmServiceChanges(new LlmServiceName("Ollama GPU"), Set.of(), form));

        assertThat(edit.editor(id).webInterfaces()).containsExactly(new WebInterfaceChoice("ui", "UI", false),
                new WebInterfaceChoice("admin", "Admin", true));
    }

    @Test
    void savesTheUrlNameKeepsItWhenTheFormDoesNotShowItAndClearsItWhenEmpty() {
        fixture.reachableAs(id, "ollama");
        assertThat(edit.editor(id).urlSegment()).isEqualTo("ollama");

        fixture.assign(id, fixture.gpu0.id());
        assertThat(fixture.repository.find(id).orElseThrow().urlName()).contains(new LlmServiceUrlName("ollama"));

        fixture.reachableAs(id, " ");
        assertThat(edit.editor(id).urlSegment()).isEqualTo(id.value());
    }

    @Test
    void rejectsTheUrlNameOfAnotherRunningServiceWhileThisOneRuns() {
        LlmServiceId other = fixture.createService("Ollama old");
        fixture.reachableAs(other, "ollama");
        fixture.lifecycle().start(other, ConflictResolution.START_ANYWAY);
        fixture.lifecycle().start(id, ConflictResolution.START_ANYWAY);

        assertThatIllegalArgumentException().isThrownBy(() -> fixture.reachableAs(id, "ollama")).withMessageContaining("Ollama old");

        fixture.lifecycle().stop(other);
        fixture.reachableAs(id, "ollama");
        assertThat(edit.editor(id).urlSegment()).isEqualTo("ollama");
    }

    @Test
    void appliesAPickedImageVersionThroughTheServiceType() {
        LlmServiceChanges picked = new LlmServiceChanges(new LlmServiceName("Ollama"), Set.of(),
                Map.of("context", List.of("4096"), "token", List.of("")), Optional.of("fake/llm:2"));

        assertThat(edit.submit(id, picked)).isInstanceOf(EditOutcome.Saved.class);

        assertThat(fixture.repository.find(id).orElseThrow().settings()).containsEntry("image", "fake/llm:2");
    }

    @Test
    void offersImageVersionsOfAManagedServiceWhileTheCheckIsOn() {
        assertThat(edit.editor(id).imageVersions()).isTrue();
        assertThat(edit.editor(id).imageField()).contains("image");

        fixture.imageUpdateSettings.save(fixture.imageUpdateSettings.load().changed(false, Duration.ofDays(1), Instant.EPOCH));

        assertThat(edit.editor(id).imageVersions()).isFalse();
    }

    @Test
    void storesSecretsSeparatelyAndNeverRendersThem() {
        edit.submit(id, changes("Ollama GPU", Set.of(), "4096", "s3cret"));

        assertThat(fixture.secrets.secretsOf(id)).containsEntry("token", "s3cret");
        assertThat(fixture.repository.find(id).orElseThrow().settings()).doesNotContainKey("token");
        assertThat(edit.editor(id).settingsHtml()).contains("token=set").doesNotContain("s3cret");
    }

    @Test
    void keepsTheStoredSecretWhenTheFieldIsLeftEmpty() {
        edit.submit(id, changes("Ollama GPU", Set.of(), "4096", "s3cret"));

        edit.submit(id, changes("Ollama GPU", Set.of(), "2048", ""));

        assertThat(fixture.secrets.secretsOf(id)).containsEntry("token", "s3cret");
    }

    @Test
    void returnsThePluginsPageWithoutSavingWhenItRejectsTheForm() {
        EditOutcome outcome = edit.submit(id, changes("Renamed", Set.of(fixture.gpu0.id()), "lots", ""));

        assertThat(outcome).isInstanceOfSatisfying(EditOutcome.Invalid.class, invalid -> {
            assertThat(invalid.editor().settingsHtml()).isEqualTo("context must be a number");
            assertThat(invalid.editor().name()).isEqualTo(new LlmServiceName("Renamed"));
        });
        assertThat(fixture.repository.find(id).orElseThrow().name()).isEqualTo(new LlmServiceName("Ollama GPU"));
    }

    @Test
    void keepsAndShowsAssignedDevicesThatAreMissing() {
        edit.submit(id, changes("Ollama GPU", Set.of(fixture.gpu1.id()), "4096", ""));
        fixture.discovery.remove(fixture.gpu1);

        assertThat(edit.editor(id).devices()).filteredOn(DeviceChoice::missing).extracting(DeviceChoice::id)
                .containsExactly(fixture.gpu1.id());
        assertThat(edit.submit(id, changes("Ollama GPU", Set.of(fixture.gpu1.id()), "4096", "")))
                .isInstanceOf(EditOutcome.Saved.class);
    }

    @Test
    void rejectsDevicesThatAreNeitherFoundNorAssigned() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> edit.submit(id, changes("Ollama GPU", Set.of(new LlmDeviceId("0000:99:00.0")), "4096", "")));
    }

    @Test
    void cannotEditServicesOfATypeNoPluginProvides() {
        fixture.removeFakePlugin();

        assertThatThrownBy(() -> edit.editor(id)).isInstanceOf(LlmServiceNotEditableException.class);
    }

    private LlmServiceChanges changes(String name, Set<LlmDeviceId> devices, String context, String token) {
        return new LlmServiceChanges(new LlmServiceName(name), devices,
                Map.of("context", List.of(context), "token", List.of(token)));
    }
}
