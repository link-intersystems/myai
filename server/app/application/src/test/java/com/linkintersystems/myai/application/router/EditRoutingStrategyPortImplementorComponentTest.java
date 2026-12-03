package com.linkintersystems.myai.application.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.port.in.router.RoutingStrategyChanges;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNameTakenException;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.in.router.StrategyEditOutcome;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EditRoutingStrategyPortImplementorComponentTest {

    private final RouterFixture fixture = new RouterFixture();
    private final EditRoutingStrategyPortImplementor editing = fixture.editing();
    private final RoutingStrategyId fake = fixture.fakeStrategy("Fake");

    @Test
    void showsThePluginsPageWithTheDefaultSettingsAndTheServices() {
        fixture.externalService("Remote");

        assertThat(editing.editor(fake).settingsHtml()).isEqualTo("level=1 services=1");
        assertThat(editing.editor(fake).name()).isEqualTo(new RoutingStrategyName("Fake"));
        assertThat(editing.editor(fake).typeDisplayName()).isEqualTo("Fake routing");
        assertThat(editing.editor(fake).active()).isFalse();
        assertThat(editing.editor(fake).apiMode()).isEqualTo(RouterApiMode.OPENAI);
    }

    @Test
    void savesWhatThePluginAcceptsAndTheNewName() {
        assertThat(editing.submit(fake, changes("Renamed", "7"))).isInstanceOf(StrategyEditOutcome.Saved.class);

        assertThat(fixture.settings.load().find(fake)).hasValueSatisfying(strategy -> {
            assertThat(strategy.name()).isEqualTo(new RoutingStrategyName("Renamed"));
            assertThat(strategy.settings()).isEqualTo(Map.of("level", "7"));
        });
        assertThat(editing.editor(fake).settingsHtml()).startsWith("level=7");
    }

    @Test
    void savesTheRouterApiModeOfEachStrategy() {
        RoutingStrategyId other = fixture.fakeStrategy("Other");

        editing.submit(fake, new RoutingStrategyChanges(new RoutingStrategyName("Fake"), Optional.of(RouterApiMode.ANTHROPIC),
                Map.of("level", List.of("1"))));

        assertThat(editing.editor(fake).apiMode()).isEqualTo(RouterApiMode.ANTHROPIC);
        assertThat(editing.editor(other).apiMode()).isEqualTo(RouterApiMode.OPENAI);
    }

    @Test
    void savesTheEffortOfAStrategyAndKeepsItWhenAFormLeavesItOut() {
        assertThat(editing.editor(fake).effort()).isEqualTo(EffortOverride.NONE);

        editing.submit(fake, new RoutingStrategyChanges(new RoutingStrategyName("Fake"), Optional.empty(), Optional.of(EffortOverride.HIGH),
                Map.of("level", List.of("1"))));
        editing.submit(fake, changes("Fake", "2"));

        assertThat(editing.editor(fake).effort()).isEqualTo(EffortOverride.HIGH);
    }

    @Test
    void keepsTheSettingsOfEachStrategyOfOneTypeApart() {
        RoutingStrategyId other = fixture.fakeStrategy("Other");

        editing.submit(other, changes("Other", "5"));

        assertThat(editing.editor(fake).settingsHtml()).startsWith("level=1");
        assertThat(editing.editor(other).settingsHtml()).startsWith("level=5");
    }

    @Test
    void showsRejectionsAndPreviewsWithoutSaving() {
        assertThat(editing.submit(fake, changes("Fake", "high"))).isInstanceOfSatisfying(StrategyEditOutcome.Shown.class,
                shown -> assertThat(shown.editor().settingsHtml()).isEqualTo("level must be a number"));
        assertThat(editing.submit(fake, new RoutingStrategyChanges(new RoutingStrategyName("Fake"), Optional.empty(),
                Map.of("level", List.of("9"), "test", List.of("on")))))
                .isInstanceOfSatisfying(StrategyEditOutcome.Shown.class,
                        shown -> assertThat(shown.editor().settingsHtml()).isEqualTo("tested 9"));
        assertThat(fixture.settings.load().find(fake)).hasValueSatisfying(
                strategy -> assertThat(strategy.settings()).isEqualTo(Map.of("level", "1")));
    }

    @Test
    void rejectsANameAnotherStrategyHas() {
        fixture.fakeStrategy("Other");

        assertThatExceptionOfType(RoutingStrategyNameTakenException.class)
                .isThrownBy(() -> editing.submit(fake, changes("other", "1")));
    }

    @Test
    void rejectsUnknownStrategies() {
        assertThatExceptionOfType(RoutingStrategyNotFoundException.class)
                .isThrownBy(() -> editing.editor(new RoutingStrategyId("gone")));
    }

    private RoutingStrategyChanges changes(String name, String level) {
        return new RoutingStrategyChanges(new RoutingStrategyName(name), Optional.empty(), Map.of("level", List.of(level)));
    }
}
