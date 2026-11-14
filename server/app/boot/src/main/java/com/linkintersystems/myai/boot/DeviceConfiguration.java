package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.sysfs.GpuNameDatabases;
import com.linkintersystems.myai.adapter.sysfs.IntegratedGpus;
import com.linkintersystems.myai.adapter.sysfs.SysfsLlmDeviceDiscoveryPortImplementor;
import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DeviceProperties.class)
public class DeviceConfiguration {

    @Bean
    ListLlmDevicesPort listLlmDevicesPort(DeviceProperties properties) {
        return new ListLlmDevicesPortImplementor(new SysfsLlmDeviceDiscoveryPortImplementor(properties.sysRoot(),
                properties.procRoot(), new IntegratedGpus(properties.integratedGpus()),
                new GpuNameDatabases(properties.amdgpuIds(), properties.pciIds())));
    }
}
