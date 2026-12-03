package com.linkintersystems.myai.domain.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RouterSettingsTest {

    private final RoutingStrategyConfig first = strategy("first", "1");
    private final RoutingStrategyConfig second = strategy("second", "2");

    @Test
    void activatesOneStrategyAtATime() {
        RouterSettings settings = RouterSettings.NONE.with(first).with(second).activated(first.id()).activated(second.id());

        assertThat(settings.active()).contains(second);
        assertThat(settings.isActive(first.id())).isFalse();
        assertThat(settings.deactivated().active()).isEmpty();
    }

    @Test
    void replacesAStrategyWithTheSameIdInPlace() {
        RoutingStrategyConfig changed = first.configured(new RoutingStrategyName("Changed"), Map.of("level", "9"));

        RouterSettings settings = RouterSettings.NONE.with(first).with(second).with(changed);

        assertThat(settings.strategies()).containsExactly(changed, second);
    }

    @Test
    void removingTheActiveStrategyLeavesNoneActive() {
        RouterSettings settings = RouterSettings.NONE.with(first).with(second).activated(first.id());

        assertThat(settings.without(first.id())).isEqualTo(new RouterSettings(Optional.empty(), List.of(second)));
        assertThat(settings.without(second.id()).active()).contains(first);
    }

    @Test
    void aStrategyAnswersInOpenAiUntilAnotherApiModeIsChosenAndKeepsItWhenConfigured() {
        RoutingStrategyConfig anthropic = first.answeringIn(RouterApiMode.ANTHROPIC);

        assertThat(first.apiMode()).isEqualTo(RouterApiMode.OPENAI);
        assertThat(anthropic.configured(new RoutingStrategyName("Changed"), Map.of()).apiMode()).isEqualTo(RouterApiMode.ANTHROPIC);
    }

    @Test
    void aStrategyOverridesNoEffortUntilOneIsChosenAndKeepsItWhenConfiguredOrAnsweringInAnotherApi() {
        RoutingStrategyConfig high = first.overridingEffort(EffortOverride.HIGH);

        assertThat(first.effort()).isEqualTo(EffortOverride.NONE);
        assertThat(high.configured(new RoutingStrategyName("Changed"), Map.of()).answeringIn(RouterApiMode.ANTHROPIC).effort())
                .isEqualTo(EffortOverride.HIGH);
    }

    @Test
    void rejectsAnActiveStrategyThatDoesNotExistAndDuplicateIds() {
        assertThatIllegalArgumentException().isThrownBy(() -> RouterSettings.NONE.activated(first.id()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RouterSettings(Optional.empty(), List.of(first, first)));
    }

    @Test
    void comparesNamesIgnoringCaseAndRejectsBlankOrLongNames() {
        assertThat(new RoutingStrategyName(" Fast ").sameAs(new RoutingStrategyName("FAST"))).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> new RoutingStrategyName(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> new RoutingStrategyName("x".repeat(65)));
    }

    private RoutingStrategyConfig strategy(String id, String level) {
        return new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(id),
                new RoutingStrategyTypeId("model-based"), Map.of("level", level));
    }
}
