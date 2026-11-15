package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryCredentials;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.image.ImageUpdateProblem;
import com.linkintersystems.myai.port.out.registry.RegistryLoginRejectedException;
import com.linkintersystems.myai.port.out.registry.RegistryRateLimitedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ImageUpdateCheckPortImplementorComponentTest {

    private static final Instant START = Instant.parse("2026-11-15T10:00:00Z");
    private static final ImageRepository FAKE_LLM = new ImageRepository("docker.io", "fake/llm");
    private static final List<RegistryTag> TAGS = List.of(new RegistryTag("2", Optional.of(START)), new RegistryTag("1", Optional.empty()));

    private final LlmServiceFixture fixture = new LlmServiceFixture();

    @Test
    void checksEveryManagedServiceWithOneRegistryRequestPerRepository() {
        fixture.registry.putTags(FAKE_LLM, TAGS);
        LlmServiceId first = fixture.createService("First");
        LlmServiceId second = fixture.createService("Second");
        fixture.create().create(new LlmServiceTypeId("fake-external"), new LlmServiceName("Remote"));

        checkAt(START);

        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isEqualTo(1);
        assertThat(fixture.imageUpdateChecks.findAll()).extracting(ImageUpdateCheck::service).containsExactly(first, second);
        assertThat(fixture.imageUpdateChecks.find(first).orElseThrow().tags()).isEqualTo(TAGS);
    }

    @Test
    void asksTheRegistryWithTheCredentialOfItsHostOnly() {
        RegistryCredential dockerHub = new RegistryCredential(new RegistryHost("docker.io"), "whale", new Secret("s3cret"), START);
        fixture.registryCredentials.save(RegistryCredentials.NONE.with(dockerHub)
                .with(new RegistryCredential(new RegistryHost("ghcr.io"), "octocat", new Secret("other"), START)));
        fixture.createService("First");

        checkAt(START);

        assertThat(fixture.registry.lastCredential(FAKE_LLM)).contains(dockerHub);
    }

    @Test
    void reportsARejectedCredentialAsSuch() {
        fixture.registry.fail(FAKE_LLM, new RegistryLoginRejectedException(new RegistryHost("docker.io")));
        fixture.createService("First");

        checkAt(START);

        assertThat(fixture.imageUpdateCheck(clockAt(START)).problems()).singleElement().satisfies(problem -> {
            assertThat(problem.reason()).isEqualTo("The registry docker.io rejected the registry credential");
            assertThat(problem.credentialRejected()).isTrue();
        });
    }

    @Test
    void checksNothingWhileSwitchedOff() {
        fixture.createService("First");
        fixture.imageUpdateSettings.save(fixture.imageUpdateSettings.load().changed(false, Duration.ofDays(1), START));

        checkAt(START);

        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isZero();
    }

    @Test
    void checksAgainOnlyOnceTheIntervalHasPassed() {
        fixture.createService("First");

        checkAt(START);
        checkAt(START.plus(Duration.ofHours(23)));
        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isEqualTo(1);

        checkAt(START.plus(Duration.ofHours(24)));
        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isEqualTo(2);
    }

    @Test
    void checksAgainWithinTheIntervalOnceSwitchedOnAgain() {
        fixture.createService("First");
        checkAt(START);

        fixture.imageUpdateSettings.save(fixture.imageUpdateSettings.load().changed(false, Duration.ofDays(1), START.plusSeconds(10)));
        fixture.imageUpdateSettings.save(fixture.imageUpdateSettings.load().changed(true, Duration.ofDays(1), START.plusSeconds(20)));
        checkAt(START.plusSeconds(60));

        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isEqualTo(2);
    }

    @Test
    void aFailureKeepsTheLastTagsAndARateLimitHoldsTheNextCheckBack() {
        LlmServiceId service = fixture.createService("First");
        fixture.registry.putTags(FAKE_LLM, TAGS);
        checkAt(START);
        Instant failedAt = START.plus(Duration.ofDays(1));
        fixture.registry.fail(FAKE_LLM, new RegistryRateLimitedException("limited", Optional.of(failedAt.plus(Duration.ofDays(2)))));

        checkAt(failedAt);
        checkAt(failedAt.plus(Duration.ofDays(1)));

        assertThat(fixture.registry.tagRequests(FAKE_LLM)).isEqualTo(2);
        assertThat(fixture.imageUpdateChecks.find(service).orElseThrow().tags()).isEqualTo(TAGS);
        assertThat(fixture.imageUpdateCheck(clockAt(failedAt)).problems()).singleElement().satisfies(problem -> {
            assertThat(problem.name().value()).isEqualTo("First");
            assertThat(problem.reason()).isEqualTo("The registry is rate-limiting requests");
            assertThat(problem.at()).isEqualTo(failedAt);
            assertThat(problem.retryAt()).contains(failedAt.plus(Duration.ofDays(2)));
        });
    }

    @Test
    void aSuccessfulCheckClearsTheProblem() {
        fixture.createService("First");
        fixture.registry.fail(FAKE_LLM, new RegistryRateLimitedException("limited", Optional.empty()));
        checkAt(START);
        fixture.registry.recover(FAKE_LLM);

        checkAt(START.plus(Duration.ofDays(1)));

        assertThat(fixture.imageUpdateCheck(clockAt(START)).problems()).extracting(ImageUpdateProblem::reason).isEmpty();
    }

    @Test
    void storesTheRegistryDigestOfAFloatingTag() {
        LlmServiceId service = fixture.createService("First");
        setImage(service, "fake/llm:latest");
        fixture.registry.putDigest(FAKE_LLM, "latest", new ImageDigest("sha256:abc"));

        checkAt(START);

        assertThat(fixture.imageUpdateChecks.find(service).orElseThrow().digests()).containsExactly(Map.entry("latest", new ImageDigest("sha256:abc")));
    }

    @Test
    void keepsTheTagsWhenTheDigestOfAFloatingTagIsUnknown() {
        LlmServiceId service = fixture.createService("First");
        setImage(service, "fake/llm:latest");
        fixture.registry.putTags(FAKE_LLM, TAGS);

        checkAt(START);

        ImageUpdateCheck check = fixture.imageUpdateChecks.find(service).orElseThrow();
        assertThat(check.tags()).isEqualTo(TAGS);
        assertThat(check.digests()).isEmpty();
        assertThat(check.failure()).isEmpty();
    }

    @Test
    void checksAtOnceWhenTheImageMovedToAnotherRepository() {
        LlmServiceId service = fixture.createService("First");
        checkAt(START);
        setImage(service, "ghcr.io/team/llm:1");

        checkAt(START.plusSeconds(60));

        assertThat(fixture.imageUpdateChecks.find(service).orElseThrow().repository()).isEqualTo(new ImageRepository("ghcr.io", "team/llm"));
    }

    private void setImage(LlmServiceId id, String image) {
        LlmService service = fixture.repository.find(id).orElseThrow();
        Map<String, String> settings = new LinkedHashMap<>(service.settings());
        settings.put("image", image);
        fixture.repository.save(service.configured(service.name(), settings, service.devices()));
    }

    private void checkAt(Instant now) {
        fixture.imageUpdateCheck(clockAt(now)).checkDue();
    }

    private Clock clockAt(Instant now) {
        return Clock.fixed(now, ZoneOffset.UTC);
    }
}
