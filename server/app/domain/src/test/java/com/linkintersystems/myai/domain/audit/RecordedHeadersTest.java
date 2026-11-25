package com.linkintersystems.myai.domain.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class RecordedHeadersTest {

    @Test
    void leavesOutCredentialsInAnyCase() {
        Map<String, String> headers = new RecordedHeaders(Map.of("Authorization", "Bearer t", "X-API-KEY", "k",
                "Cookie", "c", "User-Agent", "claude-cli/2.1")).withoutCredentials();

        assertThat(headers).containsOnlyKeys("User-Agent");
    }
}
