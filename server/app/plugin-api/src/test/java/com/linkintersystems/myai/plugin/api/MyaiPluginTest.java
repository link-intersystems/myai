package com.linkintersystems.myai.plugin.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MyaiPluginTest {

    @Test
    void apiVersionIsTheOnePluginJarsAreBuiltWith() {
        assertThat(MyaiPlugin.API_VERSION).isEqualTo(System.getProperty("myai.pluginApiVersion"));
    }
}
