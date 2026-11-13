package com.linkintersystems.myai.adapter.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class WebAdapterConfiguration {

    @Bean
    ShellController shellController() {
        return new ShellController();
    }
}
