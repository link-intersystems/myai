package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RemoveLlmServicePortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();

    @Test
    void removesTheServiceAndItsSecretsEvenIfItsTypeIsUnknown() {
        LlmServiceId id = fixture.createService("Ollama");
        fixture.edit().submit(id, new LlmServiceChanges(new LlmServiceName("Ollama"), Set.of(),
                Map.of("context", List.of("4096"), "token", List.of("s3cret"))));
        fixture.removeFakePlugin();

        fixture.remove().remove(id);

        assertThat(fixture.repository.findAll()).isEmpty();
        assertThat(fixture.secrets.secretsOf(id)).isEmpty();
    }

    @Test
    void forgetsThatARemovedServiceWasRunning() {
        LlmServiceId id = fixture.createService("Ollama");
        fixture.lifecycle().start(id, ConflictResolution.ASK);

        fixture.remove().remove(id);

        assertThat(fixture.runState.running()).isEmpty();
    }

    @Test
    void removesTheImageUpdateCheckOfTheService() {
        LlmServiceId id = fixture.createService("Ollama");
        fixture.imageUpdateCheck(Clock.systemUTC()).checkDue();

        fixture.remove().remove(id);

        assertThat(fixture.imageUpdateChecks.find(id)).isEmpty();
    }

    @Test
    void dropsARemovedExternalServiceFromTheInactiveOnes() {
        LlmServiceId id = fixture.createExternalService("Remote");
        fixture.activation().deactivate(id);

        fixture.remove().remove(id);

        assertThat(fixture.activations.load().services()).isEmpty();
    }

    @Test
    void removesTheServiceFromEveryLlmProfileAndKeepsTheActiveOne() {
        LlmServiceId id = fixture.createService("Ollama");
        LlmServiceId other = fixture.createExternalService("Remote");
        LlmProfile profile = new LlmProfile(new LlmProfileId("coding"), new LlmProfileName("Coding"), Set.of(id, other),
                Optional.empty());
        fixture.profiles.save(LlmProfiles.NONE.with(profile).activated(profile.id()));

        fixture.remove().remove(id);

        assertThat(fixture.profiles.load().find(profile.id())).hasValueSatisfying(
                stored -> assertThat(stored.services()).containsExactly(other));
        assertThat(fixture.profiles.load().activeProfile()).contains(profile.id());
    }

    @Test
    void rejectsUnknownServices() {
        assertThatThrownBy(() -> fixture.remove().remove(new LlmServiceId("gone")))
                .isInstanceOf(LlmServiceNotFoundException.class);
    }
}
