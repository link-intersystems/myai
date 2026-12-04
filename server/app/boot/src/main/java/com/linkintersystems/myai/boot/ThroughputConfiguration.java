package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonThroughputSettingsRepositoryPortImplementor;
import com.linkintersystems.myai.application.throughput.ThroughputMeteringPortImplementor;
import com.linkintersystems.myai.application.throughput.ViewThroughputPortImplementor;
import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.port.in.throughput.ThroughputMeteringPort;
import com.linkintersystems.myai.port.in.throughput.ViewThroughputPort;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ThroughputConfiguration {

    private static final int AVERAGED_RESPONSES = 10;

    @Bean
    ThroughputHistory throughputHistory() {
        return new ThroughputHistory(AVERAGED_RESPONSES);
    }

    @Bean
    ThroughputSettingsRepositoryPort throughputSettingsRepositoryPort(ServiceProperties properties) {
        return new JsonThroughputSettingsRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    ThroughputMeteringPort throughputMeteringPort(ThroughputSettingsRepositoryPort settings, ThroughputHistory history) {
        return new ThroughputMeteringPortImplementor(settings, history);
    }

    @Bean
    ViewThroughputPort viewThroughputPort(ThroughputSettingsRepositoryPort settings, ThroughputHistory history) {
        return new ViewThroughputPortImplementor(settings, history);
    }
}
