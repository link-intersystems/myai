package com.linkintersystems.myai.plugin.api;

public interface ServicePanel {

    Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context);

    ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context);
}
