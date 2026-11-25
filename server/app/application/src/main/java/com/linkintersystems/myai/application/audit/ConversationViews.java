package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.plugin.api.Part;
import com.linkintersystems.myai.port.in.audit.MessageView;
import com.linkintersystems.myai.port.in.audit.PartView;
import java.util.List;
import java.util.Objects;

final class ConversationViews {

    List<MessageView> of(List<Message> messages) {
        return Objects.requireNonNull(messages, "messages").stream()
                .map(message -> new MessageView(message.role(), message.parts().stream().map(this::of).toList()))
                .toList();
    }

    private PartView of(Part part) {
        return switch (part) {
            case Part.Text text -> new PartView(PartView.Kind.TEXT, "", text.text());
            case Part.ToolCall call -> new PartView(PartView.Kind.TOOL_CALL, call.name(), call.arguments());
            case Part.ToolResult result -> new PartView(result.error() ? PartView.Kind.TOOL_ERROR : PartView.Kind.TOOL_RESULT,
                    result.callId(), result.content());
            case Part.Unknown unknown -> new PartView(PartView.Kind.OTHER, unknown.type(), unknown.json());
        };
    }
}
