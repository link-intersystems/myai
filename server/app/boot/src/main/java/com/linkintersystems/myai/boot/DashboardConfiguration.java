package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.scheduler.DeviceSampler;
import com.linkintersystems.myai.adapter.sysfs.SysfsDeviceMetricsPortImplementor;
import com.linkintersystems.myai.application.dashboard.SampleDeviceMetricsPortImplementor;
import com.linkintersystems.myai.application.dashboard.ViewDashboardPortImplementor;
import com.linkintersystems.myai.application.device.ViewLlmDevicesPortImplementor;
import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.port.in.dashboard.SampleDeviceMetricsPort;
import com.linkintersystems.myai.port.in.dashboard.ViewDashboardPort;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.device.ViewLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.in.throughput.ViewThroughputPort;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPort;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class DashboardConfiguration {

    private static final Duration HISTORY = Duration.ofMinutes(5);
    private static final Duration SAMPLING_INTERVAL = Duration.ofSeconds(5);

    @Bean
    DeviceHistories deviceHistories() {
        return new DeviceHistories(HISTORY);
    }

    @Bean
    DeviceMetricsPort deviceMetricsPort(DeviceProperties properties) {
        return new SysfsDeviceMetricsPortImplementor(properties.sysRoot(), properties.procRoot());
    }

    @Bean
    SampleDeviceMetricsPort sampleDeviceMetricsPort(DeviceMetricsPort metrics, DeviceHistories histories) {
        return new SampleDeviceMetricsPortImplementor(metrics, histories, Clock.systemUTC());
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    DeviceSampler deviceSampler(SampleDeviceMetricsPort sampling) {
        return new DeviceSampler(sampling, SAMPLING_INTERVAL);
    }

    @Bean
    ViewDashboardPort viewDashboardPort(ListLlmServicesPort services, ServicePanelPort panels, ViewLlmDevicesPort devices,
            ViewThroughputPort throughput) {
        return new ViewDashboardPortImplementor(services, panels, devices, throughput);
    }

    @Bean
    ViewLlmDevicesPort viewLlmDevicesPort(ListLlmDevicesPort devices, DeviceMetricsPort metrics, DeviceHistories histories,
            ListLlmServicesPort services) {
        return new ViewLlmDevicesPortImplementor(devices, metrics, histories, services);
    }
}
