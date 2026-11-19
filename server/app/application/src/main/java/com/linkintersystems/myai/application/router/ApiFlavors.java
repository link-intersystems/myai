package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.RequestKind;
import java.util.Optional;
import java.util.Set;

final class ApiFlavors {

    Optional<ApiFlavor> ofClient(RequestKind kind) {
        return switch (kind) {
            case MESSAGES -> Optional.of(ApiFlavor.ANTHROPIC);
            case CHAT_COMPLETIONS -> Optional.of(ApiFlavor.OPENAI);
            case MODELS, OTHER -> Optional.empty();
        };
    }

    ApiFlavor of(RouterApiMode mode) {
        return switch (mode) {
            case ANTHROPIC -> ApiFlavor.ANTHROPIC;
            case OPENAI -> ApiFlavor.OPENAI;
        };
    }

    Optional<ApiFlavor> translatableTo(ApiFlavor client, Set<ApiFlavor> spoken) {
        ApiFlavor other = client == ApiFlavor.ANTHROPIC ? ApiFlavor.OPENAI : ApiFlavor.ANTHROPIC;
        return spoken.contains(other) ? Optional.of(other) : Optional.empty();
    }

    String pathOf(ApiFlavor flavor) {
        return flavor == ApiFlavor.ANTHROPIC ? "/v1/messages" : "/v1/chat/completions";
    }

    String queryOf(String path) {
        return path.contains("?") ? path.substring(path.indexOf('?')) : "";
    }
}
