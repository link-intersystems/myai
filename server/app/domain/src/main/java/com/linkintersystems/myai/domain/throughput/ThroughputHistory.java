package com.linkintersystems.myai.domain.throughput;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ThroughputHistory {

    private final int window;
    private final Map<Key, Deque<TokenRate>> rates = new LinkedHashMap<>();

    public ThroughputHistory(int window) {
        if (window < 1) {
            throw new IllegalArgumentException("The throughput window needs at least one sample: " + window);
        }
        this.window = window;
    }

    public synchronized void record(String service, String model, TokenRate rate) {
        Objects.requireNonNull(rate, "rate");
        Deque<TokenRate> recent = rates.computeIfAbsent(new Key(service, model), key -> new ArrayDeque<>());
        recent.addLast(rate);
        if (recent.size() > window) {
            recent.removeFirst();
        }
    }

    public synchronized List<ModelThroughput> of(String service) {
        Objects.requireNonNull(service, "service");
        return rates.entrySet().stream().filter(entry -> entry.getKey().service().equals(service))
                .map(entry -> throughput(entry.getKey().model(), entry.getValue())).toList();
    }

    public synchronized void clear() {
        rates.clear();
    }

    private ModelThroughput throughput(String model, Deque<TokenRate> recent) {
        double average = recent.stream().mapToDouble(TokenRate::tokensPerSecond).average().orElseThrow();
        return new ModelThroughput(model, recent.getLast(), new TokenRate(average), recent.size());
    }

    private record Key(String service, String model) {

        private Key {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(model, "model");
        }
    }
}
