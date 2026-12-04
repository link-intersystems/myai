package com.linkintersystems.myai.port.in.throughput;

public interface ThroughputMeteringPort {

    boolean enabled();

    void enable(boolean enabled);
}
