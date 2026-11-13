package com.linkintersystems.myai.boot.testplugin;

import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.List;

public final class GreetingPlugin implements MyaiPlugin {

    @Override
    public List<String> assets() {
        return List.of("greeting.css");
    }
}
