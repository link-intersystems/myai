package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.web.WebAdapterConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({WebAdapterConfiguration.class, PluginConfiguration.class, DeviceConfiguration.class,
        ServiceConfiguration.class, RouterConfiguration.class, DashboardConfiguration.class,
        ThroughputConfiguration.class})
public class MyaiApplication {

    public static void main(String[] args) {
        SpringApplication.run(MyaiApplication.class, args);
    }
}
