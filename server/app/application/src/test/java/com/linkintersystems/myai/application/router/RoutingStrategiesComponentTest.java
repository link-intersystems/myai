package com.linkintersystems.myai.application.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.router.RoutingStrategiesView;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNameTakenException;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.in.router.RoutingStrategyTypeView;
import com.linkintersystems.myai.port.in.router.RoutingStrategyView;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoutingStrategiesComponentTest {

    private final RouterFixture fixture = new RouterFixture();

    @Test
    void createsInactiveStrategiesWithTheDefaultSettingsOfTheirType() {
        RoutingStrategyId id = fixture.fakeStrategy("Fake");

        assertThat(fixture.settings.load().find(id)).hasValueSatisfying(
                strategy -> assertThat(strategy.settings()).isEqualTo(Map.of("level", "1")));
        assertThat(fixture.list().strategies().strategies())
                .extracting(RoutingStrategyView::name, RoutingStrategyView::typeDisplayName, RoutingStrategyView::active)
                .containsExactly(tuple(new RoutingStrategyName("Fake"), Optional.of("Fake routing"), false));
        assertThat(fixture.list().strategies().noneActive()).isTrue();
    }

    @Test
    void listsTheTypesAStrategyCanBeCreatedOf() {
        assertThat(fixture.list().strategies().types()).extracting(RoutingStrategyTypeView::displayName)
                .containsExactly("Fake routing");
    }

    @Test
    void rejectsTypesNoPluginProvidesAndNamesThatAreTaken() {
        fixture.fakeStrategy("Fake");

        assertThatIllegalArgumentException().isThrownBy(() -> fixture.creation()
                .create(new RoutingStrategyTypeId("gone"), new RoutingStrategyName("Gone")));
        assertThatExceptionOfType(RoutingStrategyNameTakenException.class).isThrownBy(() -> fixture.fakeStrategy("FAKE"));
    }

    @Test
    void activatesAtMostOneStrategy() {
        RoutingStrategyId first = fixture.fakeStrategy("First");
        RoutingStrategyId second = fixture.fakeStrategy("Second");

        fixture.activation().activate(first);
        fixture.activation().activate(second);

        assertThat(fixture.list().strategies().strategies()).extracting(RoutingStrategyView::id, RoutingStrategyView::active)
                .containsExactly(tuple(first, false), tuple(second, true));
    }

    @Test
    void deactivatesTheActiveStrategy() {
        fixture.activation().activate(fixture.fakeStrategy("Fake"));

        fixture.activation().deactivate();

        assertThat(fixture.list().strategies().noneActive()).isTrue();
    }

    @Test
    void removesAStrategyAndDeactivatesItIfItWasActive() {
        RoutingStrategyId id = fixture.fakeStrategy("Fake");
        fixture.activation().activate(id);

        fixture.removal().remove(id);

        assertThat(fixture.list().strategies().strategies()).isEmpty();
        assertThat(fixture.settings.load().activeStrategy()).isEmpty();
    }

    @Test
    void removingAStrategyRemovesItFromEveryLlmProfileAndKeepsTheActiveOne() {
        RoutingStrategyId id = fixture.fakeStrategy("Fake");
        LlmProfile profile = new LlmProfile(new LlmProfileId("coding"), new LlmProfileName("Coding"), Set.of(), Optional.of(id));
        fixture.profiles.save(LlmProfiles.NONE.with(profile).activated(profile.id()));

        fixture.removal().remove(id);

        assertThat(fixture.profiles.load().find(profile.id())).hasValueSatisfying(
                stored -> assertThat(stored.routingStrategy()).isEmpty());
        assertThat(fixture.profiles.load().activeProfile()).contains(profile.id());
    }

    @Test
    void rejectsUnknownStrategies() {
        RoutingStrategyId gone = new RoutingStrategyId("gone");

        assertThatExceptionOfType(RoutingStrategyNotFoundException.class).isThrownBy(() -> fixture.activation().activate(gone));
        assertThatExceptionOfType(RoutingStrategyNotFoundException.class).isThrownBy(() -> fixture.removal().remove(gone));
    }

    @Test
    void reportsAStrategyWhosePluginIsGoneAndRefusesToActivateIt() {
        RoutingStrategyId active = fixture.fakeStrategy("Active");
        RoutingStrategyId other = fixture.fakeStrategy("Other");
        fixture.activation().activate(active);
        fixture.installPlugins(List.of());

        RoutingStrategiesView view = fixture.list().strategies();

        assertThat(view.strategies()).extracting(RoutingStrategyView::isUnknownType, RoutingStrategyView::active)
                .containsExactly(tuple(true, true), tuple(true, false));
        assertThatIllegalArgumentException().isThrownBy(() -> fixture.activation().activate(other));
    }
}
