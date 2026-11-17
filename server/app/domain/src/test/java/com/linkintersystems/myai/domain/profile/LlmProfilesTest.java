package com.linkintersystems.myai.domain.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LlmProfilesTest {

    private final LlmServiceId ollama = new LlmServiceId("ollama");
    private final LlmServiceId strata = new LlmServiceId("strata");
    private final RoutingStrategyId payload = new RoutingStrategyId("payload");
    private final LlmProfile coding = profile("coding", "Coding", Set.of(ollama, strata), Optional.of(payload));
    private final LlmProfile big = profile("big", "Big model", Set.of(ollama), Optional.empty());

    @Test
    void isSwitchedOnAndEmptyByDefault() {
        assertThat(LlmProfiles.NONE.enabled()).isTrue();
        assertThat(LlmProfiles.NONE.profiles()).isEmpty();
        assertThat(LlmProfiles.NONE.active()).isEmpty();
    }

    @Test
    void replacesAProfileWithTheSameIdInPlace() {
        LlmProfile renamed = coding.configured(new LlmProfileName("Agents"), Set.of(), Optional.empty());

        LlmProfiles profiles = LlmProfiles.NONE.with(coding).with(big).with(renamed);

        assertThat(profiles.profiles()).containsExactly(renamed, big);
    }

    @Test
    void removingTheActiveProfileLeavesNoneActive() {
        LlmProfiles profiles = LlmProfiles.NONE.with(coding).with(big).activated(coding.id());

        assertThat(profiles.without(coding.id())).isEqualTo(new LlmProfiles(List.of(big), Optional.empty(), true));
        assertThat(profiles.without(big.id()).active()).contains(coding);
    }

    @Test
    void removingAServiceOrStrategyRemovesItFromEveryProfileAndKeepsTheActiveOne() {
        LlmProfiles profiles = LlmProfiles.NONE.with(coding).with(big).activated(coding.id());

        LlmProfiles withoutOllama = profiles.withoutService(ollama).withoutStrategy(payload);

        assertThat(withoutOllama.find(coding.id())).contains(profile("coding", "Coding", Set.of(strata), Optional.empty()));
        assertThat(withoutOllama.find(big.id())).hasValueSatisfying(profile -> assertThat(profile.services()).isEmpty());
        assertThat(withoutOllama.isActive(coding.id())).isTrue();
    }

    @Test
    void switchingOffClearsTheActiveProfileAndKeepsTheProfiles() {
        LlmProfiles off = LlmProfiles.NONE.with(coding).activated(coding.id()).switchedOff();

        assertThat(off.enabled()).isFalse();
        assertThat(off.active()).isEmpty();
        assertThat(off.profiles()).containsExactly(coding);
        assertThat(off.switchedOn().enabled()).isTrue();
    }

    @Test
    void endsTheActiveProfile() {
        assertThat(LlmProfiles.NONE.with(coding).activated(coding.id()).ended().active()).isEmpty();
    }

    @Test
    void tellsWhetherAnotherProfileHasTheNameIgnoringCase() {
        LlmProfiles profiles = LlmProfiles.NONE.with(coding);

        assertThat(profiles.isNameTakenByAnotherThan(big.id(), new LlmProfileName("CODING"))).isTrue();
        assertThat(profiles.isNameTakenByAnotherThan(coding.id(), new LlmProfileName("coding"))).isFalse();
    }

    @Test
    void rejectsDuplicateIdsOrNamesAndAnActiveProfileThatDoesNotExist() {
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmProfiles(List.of(coding, coding), Optional.empty(), true));
        assertThatIllegalArgumentException().isThrownBy(() -> LlmProfiles.NONE.with(coding)
                .with(profile("other", "coding", Set.of(), Optional.empty())));
        assertThatIllegalArgumentException().isThrownBy(() -> LlmProfiles.NONE.activated(coding.id()));
    }

    @Test
    void rejectsBlankOrLongNames() {
        assertThat(new LlmProfileName(" Coding ").value()).isEqualTo("Coding");
        assertThat(new LlmProfileName("x".repeat(64)).value()).hasSize(64);
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmProfileName(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmProfileName("x".repeat(65)));
    }

    private LlmProfile profile(String id, String name, Set<LlmServiceId> services, Optional<RoutingStrategyId> strategy) {
        return new LlmProfile(new LlmProfileId(id), new LlmProfileName(name), services, strategy);
    }
}
