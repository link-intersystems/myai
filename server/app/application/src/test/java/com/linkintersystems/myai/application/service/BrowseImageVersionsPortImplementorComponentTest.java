package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.image.ImageTagKind;
import com.linkintersystems.myai.port.in.image.ImageTagView;
import com.linkintersystems.myai.port.in.image.ImageVersionsUnavailableException;
import com.linkintersystems.myai.port.in.image.ImageVersionsView;
import com.linkintersystems.myai.port.out.registry.RegistryUnreachableException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BrowseImageVersionsPortImplementorComponentTest {

    private static final Instant NOW = Instant.parse("2026-11-15T10:00:00Z");
    private static final ImageRepository FAKE_LLM = new ImageRepository("docker.io", "fake/llm");

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final LlmServiceId service = fixture.createService("Fake");
    private final BrowseImageVersionsPortImplementor browse = fixture.browseImageVersions(Clock.fixed(NOW, ZoneOffset.UTC));

    BrowseImageVersionsPortImplementorComponentTest() {
        fixture.registry.putTags(FAKE_LLM, List.of(tag("1"), tag("10"), tag("2-cuda"), tag("2"), tag("latest"), tag("nightly")));
    }

    @Test
    void ordersVersionsNewestFirstThenFloatingThenUnknownAndShowsTheCurrentVariant() {
        ImageVersionsView view = browse.versions(service);

        assertThat(view.repository()).isEqualTo("docker.io/fake/llm");
        assertThat(view.currentTag()).contains("1");
        assertThat(view.variant()).contains("");
        assertThat(view.pickable()).isTrue();
        assertThat(view.tags()).extracting(ImageTagView::tag).containsExactly("10", "2", "2-cuda", "1", "latest", "nightly");
        assertThat(view.tags()).extracting(ImageTagView::rank).containsExactly(0, 1, 2, 3, 4, 5);
        assertThat(view.tags()).filteredOn(ImageTagView::shownByDefault).extracting(ImageTagView::tag).containsExactly("10", "2", "1");
        assertThat(view.tags()).filteredOn(ImageTagView::current).extracting(ImageTagView::tag).containsExactly("1");
        assertThat(view.tags()).extracting(ImageTagView::kind).containsSubsequence(ImageTagKind.VERSIONED, ImageTagKind.FLOATING, ImageTagKind.UNKNOWN);
        assertThat(view.tags().getFirst().image()).isEqualTo("fake/llm:10");
    }

    @Test
    void aServiceOnAFloatingTagSeesTheVersionedAndFloatingTags() {
        setImage("fake/llm:latest");

        ImageVersionsView view = browse.versions(service);

        assertThat(view.floating()).isTrue();
        assertThat(view.variant()).isEmpty();
        assertThat(view.tags()).filteredOn(ImageTagView::shownByDefault).extracting(ImageTagView::tag)
                .containsExactly("10", "2", "2-cuda", "1", "latest");
    }

    @Test
    void storesTheFetchAsTheServicesCheck() {
        browse.versions(service);

        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isEqualTo(1);
        assertThat(fixture.imageUpdateChecks.find(service).orElseThrow().attemptedAt()).isEqualTo(NOW);
    }

    @Test
    void aFailedFetchShowsTheErrorWithTheTagsOfTheLastCheck() {
        browse.versions(service);
        fixture.registry.fail(FAKE_LLM, new RegistryUnreachableException("down", null));

        ImageVersionsView view = fixture.browseImageVersions(Clock.fixed(NOW.plus(Duration.ofHours(1)), ZoneOffset.UTC)).versions(service);

        assertThat(view.error()).contains("The registry could not be reached");
        assertThat(view.tags()).hasSize(6);
    }

    @Test
    void isUnavailableWhileTheCheckIsOffAndForServicesThatRunElsewhere() {
        LlmServiceId remote = fixture.create().create(new LlmServiceTypeId("fake-external"), new LlmServiceName("Remote"));
        assertThatThrownBy(() -> browse.versions(remote)).isInstanceOf(ImageVersionsUnavailableException.class);

        fixture.imageUpdateSettings.save(fixture.imageUpdateSettings.load().changed(false, Duration.ofDays(1), NOW));
        assertThatThrownBy(() -> browse.versions(service)).isInstanceOf(ImageVersionsUnavailableException.class);
    }

    @Test
    void tellsTheDigestOfATagOrNothingWhenTheRegistryFails() {
        fixture.registry.putDigest(FAKE_LLM, "10", new ImageDigest("sha256:ten"));

        assertThat(browse.digestOf(service, "10")).contains("sha256:ten");
        assertThat(browse.digestOf(service, "11")).isEmpty();
    }

    private RegistryTag tag(String name) {
        return new RegistryTag(name, Optional.empty());
    }

    private void setImage(String image) {
        LlmService stored = fixture.repository.find(service).orElseThrow();
        Map<String, String> settings = new LinkedHashMap<>(stored.settings());
        settings.put("image", image);
        fixture.repository.save(stored.configured(stored.name(), settings, stored.devices()));
    }
}
