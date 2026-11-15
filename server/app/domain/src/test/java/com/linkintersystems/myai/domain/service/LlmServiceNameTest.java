package com.linkintersystems.myai.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class LlmServiceNameTest {

    @Test
    void stripsAndComparesIgnoringCase() {
        assertThat(new LlmServiceName("  Strata big ").value()).isEqualTo("Strata big");
        assertThat(new LlmServiceName("Strata").sameAs(new LlmServiceName("strata"))).isTrue();
    }

    @Test
    void rejectsBlankAndOverlongNames() {
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceName("  "));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceName("x".repeat(65)));
    }

    @Test
    void derivesAHostNameFromLettersAndDigits() {
        assertThat(new LlmServiceName("SearXNG").hostName()).contains(new LlmServiceHostName("searxng"));
        assertThat(new LlmServiceName(" Strata  big #2 ").hostName()).contains(new LlmServiceHostName("strata-big-2"));
        assertThat(new LlmServiceName("x".repeat(64)).hostName()).contains(new LlmServiceHostName("x".repeat(63)));
    }

    @Test
    void hasNoHostNameWithoutLettersOrDigits() {
        assertThat(new LlmServiceName("äöü !").hostName()).isEmpty();
    }
}
