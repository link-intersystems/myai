package com.linkintersystems.myai.application.throughput;

import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.port.in.throughput.ThroughputMeteringPort;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPort;
import java.util.Objects;

public final class ThroughputMeteringPortImplementor implements ThroughputMeteringPort {

    private final ThroughputSettingsRepositoryPort settings;
    private final ThroughputHistory history;

    public ThroughputMeteringPortImplementor(ThroughputSettingsRepositoryPort settings, ThroughputHistory history) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public boolean enabled() {
        return settings.enabled();
    }

    @Override
    public void enable(boolean enabled) {
        settings.save(enabled);
        if (!enabled) {
            history.clear();
        }
    }
}
