package com.linkintersystems.myai.application.throughput;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.throughput.ModelThroughput;
import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.port.in.throughput.ViewThroughputPort;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPort;
import java.util.List;
import java.util.Objects;

public final class ViewThroughputPortImplementor implements ViewThroughputPort {

    private final ThroughputSettingsRepositoryPort settings;
    private final ThroughputHistory history;

    public ViewThroughputPortImplementor(ThroughputSettingsRepositoryPort settings, ThroughputHistory history) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public List<ModelThroughput> throughputOf(LlmServiceId service) {
        Objects.requireNonNull(service, "service");
        return settings.enabled() ? history.of(service.value()) : List.of();
    }
}
