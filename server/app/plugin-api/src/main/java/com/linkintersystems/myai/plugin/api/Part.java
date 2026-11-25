package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public sealed interface Part {

    record Text(String text) implements Part {

        public Text {
            Objects.requireNonNull(text, "text");
        }
    }

    record ToolCall(String id, String name, String arguments) implements Part {

        public ToolCall {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(arguments, "arguments");
        }
    }

    record ToolResult(String callId, String content, boolean error) implements Part {

        public ToolResult {
            Objects.requireNonNull(callId, "callId");
            Objects.requireNonNull(content, "content");
        }
    }

    record Unknown(String type, String json) implements Part {

        public Unknown {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(json, "json");
        }
    }
}
