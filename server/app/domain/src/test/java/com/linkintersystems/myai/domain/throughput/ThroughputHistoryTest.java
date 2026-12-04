package com.linkintersystems.myai.domain.throughput;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ThroughputHistoryTest {

    private final ThroughputHistory history = new ThroughputHistory(2);

    @Test
    void keepsTheLastRateAndAveragesTheWindowPerServiceAndModel() {
        history.record("ollama", "qwen3:8b", new TokenRate(10));
        history.record("ollama", "qwen3:8b", new TokenRate(20));
        history.record("ollama", "qwen3:8b", new TokenRate(40));
        history.record("ollama", "llama3", new TokenRate(5));
        history.record("strata", "qwen3:8b", new TokenRate(99));

        assertThat(history.of("ollama")).containsExactly(
                new ModelThroughput("qwen3:8b", new TokenRate(40), new TokenRate(30), 2),
                new ModelThroughput("llama3", new TokenRate(5), new TokenRate(5), 1));
    }

    @Test
    void forgetsEverythingWhenCleared() {
        history.record("ollama", "qwen3:8b", new TokenRate(10));

        history.clear();

        assertThat(history.of("ollama")).isEmpty();
    }
}
