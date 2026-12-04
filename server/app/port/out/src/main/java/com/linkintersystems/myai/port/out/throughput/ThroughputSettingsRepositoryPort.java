package com.linkintersystems.myai.port.out.throughput;

public interface ThroughputSettingsRepositoryPort {

    boolean enabled();

    void save(boolean enabled);
}
