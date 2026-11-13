package com.linkintersystems.myai.application.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.router.RoutingStrategyView;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoutingStrategiesComponentTest {

    private final RouterFixture fixture = new RouterFixture();
    private final RoutingStrategyTypeId fake = new RoutingStrategyTypeId("fake-routing");

    @Test
    void activatesAStrategyWithItsDefaultSettings() {
        fixture.activation().activate(fake);

        assertThat(fixture.list().strategies().strategies()).extracting(RoutingStrategyView::displayName, RoutingStrategyView::active)
                .containsExactly(tuple("Fake routing", true));
        assertThat(fixture.settings.load().settingsOf(fake)).contains(Map.of("level", "1"));
    }

    @Test
    void rejectsStrategiesNoPluginProvides() {
        assertThatIllegalArgumentException().isThrownBy(() -> fixture.activation().activate(new RoutingStrategyTypeId("gone")));
    }

    @Test
    void reportsAnActiveStrategyWhosePluginIsGone() {
        fixture.activation().activate(fake);
        fixture.installPlugins(List.of());

        assertThat(fixture.list().strategies().unavailableActive()).contains(fake);
    }
}
