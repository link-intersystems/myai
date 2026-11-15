package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PullRefusalTest {

    @ParameterizedTest
    @ValueSource(strings = {"Could not pull image: unauthorized: authentication required",
            "pull access denied for team/private, repository does not exist or may require 'docker login'",
            "Get \"https://ghcr.io/v2/\": denied: denied", "no basic auth credentials"})
    void recognizesARegistryRefusingThePull(String message) {
        assertThat(new PullRefusal(new RuntimeException(message)).isRefusal()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Could not pull image: connection refused", "manifest unknown"})
    void leavesOtherFailuresAlone(String message) {
        assertThat(new PullRefusal(new RuntimeException(message)).isRefusal()).isFalse();
    }
}
