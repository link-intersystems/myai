package com.linkintersystems.myai.application.router;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.router.StrategyEditOutcome;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EditRoutingStrategyPortImplementorComponentTest {

    private final RouterFixture fixture = new RouterFixture();
    private final EditRoutingStrategyPortImplementor editing = fixture.editing();
    private final RoutingStrategyTypeId fake = new RoutingStrategyTypeId("fake-routing");

    @Test
    void showsThePluginsPageWithTheDefaultSettingsAndTheServices() {
        fixture.externalService("Remote");

        assertThat(editing.editor(fake).settingsHtml()).isEqualTo("level=1 services=1");
        assertThat(editing.editor(fake).active()).isFalse();
    }

    @Test
    void savesWhatThePluginAccepts() {
        assertThat(editing.submit(fake, Map.of("level", List.of("7")))).isInstanceOf(StrategyEditOutcome.Saved.class);

        assertThat(fixture.settings.load().settingsOf(fake)).contains(Map.of("level", "7"));
        assertThat(editing.editor(fake).settingsHtml()).startsWith("level=7");
    }

    @Test
    void showsRejectionsAndPreviewsWithoutSaving() {
        assertThat(editing.submit(fake, Map.of("level", List.of("high")))).isInstanceOfSatisfying(StrategyEditOutcome.Shown.class,
                shown -> assertThat(shown.editor().settingsHtml()).isEqualTo("level must be a number"));
        assertThat(editing.submit(fake, Map.of("level", List.of("9"), "test", List.of("on"))))
                .isInstanceOfSatisfying(StrategyEditOutcome.Shown.class,
                        shown -> assertThat(shown.editor().settingsHtml()).isEqualTo("tested 9"));
        assertThat(fixture.settings.load().settingsOf(fake)).isEmpty();
    }
}
