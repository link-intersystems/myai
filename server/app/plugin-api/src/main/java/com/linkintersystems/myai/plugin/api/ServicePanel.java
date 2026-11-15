package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface ServicePanel {

    Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context);

    default Optional<Html> renderSummary(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        return Optional.empty();
    }

    default Optional<Html> renderStoppedPanel(LlmServiceConfig config, PageContext context) {
        return Optional.empty();
    }

    ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context);
}
