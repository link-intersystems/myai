package com.linkintersystems.myai.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InactiveExternalServicesTest {

    private final LlmServiceId remote = new LlmServiceId("remote");
    private final LlmServiceId other = new LlmServiceId("other");

    @Test
    void everyServiceIsActiveUntilDeactivated() {
        assertThat(InactiveExternalServices.NONE.isActive(remote)).isTrue();

        InactiveExternalServices deactivated = InactiveExternalServices.NONE.deactivated(remote);

        assertThat(deactivated.isActive(remote)).isFalse();
        assertThat(deactivated.isActive(other)).isTrue();
    }

    @Test
    void activatingMakesTheServiceActiveAgainAndKeepsTheOthersInactive() {
        InactiveExternalServices inactive = InactiveExternalServices.NONE.deactivated(remote).deactivated(other);

        InactiveExternalServices activated = inactive.activated(remote);

        assertThat(activated.isActive(remote)).isTrue();
        assertThat(activated.isActive(other)).isFalse();
        assertThat(activated.activated(remote)).isEqualTo(activated);
    }
}
