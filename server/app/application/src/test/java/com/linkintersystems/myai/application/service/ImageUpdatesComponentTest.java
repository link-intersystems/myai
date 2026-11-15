package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ImageUpdatesComponentTest {

    private static final Instant CHECKED = Instant.parse("2026-11-15T10:00:00Z");
    private static final ImageRepository FAKE_LLM = new ImageRepository("docker.io", "fake/llm");
    private static final ImageDigest NEW_BUILD = new ImageDigest("sha256:new");
    private static final ImageDigest OLD_BUILD = new ImageDigest("sha256:old");

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final LlmServiceId service = fixture.createService("Fake");

    @Test
    void aServiceIsUpdateableWhenItsVariantHasANewerVersion() {
        checked(FAKE_LLM, "1", "2", "3-cuda");

        assertThat(updateable()).isTrue();
    }

    @Test
    void otherVariantsAndUnknownTagsDoNotCount() {
        checked(FAKE_LLM, "1", "3-cuda", "nightly");

        assertThat(updateable()).isFalse();
    }

    @Test
    void savingTheNewestVersionClearsIt() {
        checked(FAKE_LLM, "1", "2");

        setImage("fake/llm:2");

        assertThat(updateable()).isFalse();
    }

    @Test
    void aCheckOfAnotherRepositoryDoesNotCount() {
        checked(new ImageRepository("ghcr.io", "fake/llm"), "1", "2");

        assertThat(updateable()).isFalse();
    }

    @Test
    void nothingIsUpdateableWhileTheCheckIsSwitchedOff() {
        checked(FAKE_LLM, "1", "2");

        fixture.imageUpdateSettings.save(fixture.imageUpdateSettings.load().changed(false, Duration.ofDays(1), CHECKED));

        assertThat(updateable()).isFalse();
    }

    @Test
    void aServiceOnAnUnknownTagIsNeverUpdateable() {
        setImage("fake/llm:nightly");
        checked(FAKE_LLM, "1", "2");

        assertThat(updateable()).isFalse();
    }

    @Test
    void aServiceOnAFloatingTagIsUpdateableWhenTheRegistryHasAnotherBuildThanItRuns() {
        setImage("fake/llm:latest");
        fixture.imageUpdateChecks.save(new ImageUpdateCheck(service, FAKE_LLM, CHECKED, List.of(), Map.of("latest", NEW_BUILD)));
        assertThat(updateable()).as("no container yet").isFalse();

        fixture.lifecycle().start(service, ConflictResolution.ASK);
        fixture.runtime.putRegistryDigest(service, OLD_BUILD);
        assertThat(updateable()).isTrue();

        fixture.runtime.putRegistryDigest(service, NEW_BUILD);
        assertThat(updateable()).isFalse();
    }

    private void checked(ImageRepository repository, String... tags) {
        List<RegistryTag> registryTags = Arrays.stream(tags).map(tag -> new RegistryTag(tag, Optional.empty())).toList();
        fixture.imageUpdateChecks.save(new ImageUpdateCheck(service, repository, CHECKED, registryTags, Map.of()));
    }

    private void setImage(String image) {
        LlmService stored = fixture.repository.find(service).orElseThrow();
        Map<String, String> settings = new LinkedHashMap<>(stored.settings());
        settings.put("image", image);
        fixture.repository.save(stored.configured(stored.name(), settings, stored.devices()));
    }

    private boolean updateable() {
        LlmServiceSummary summary = fixture.list().services().stream().filter(found -> found.id().equals(service)).findFirst().orElseThrow();
        return summary.status().updateable();
    }
}
