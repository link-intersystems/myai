package com.linkintersystems.myai.adapter.translation;

final class StopReasons {

    String toAnthropic(String openAiFinishReason) {
        return switch (openAiFinishReason) {
            case "length" -> "max_tokens";
            case "tool_calls", "function_call" -> "tool_use";
            default -> "end_turn";
        };
    }

    String toOpenAi(String anthropicStopReason) {
        return switch (anthropicStopReason) {
            case "max_tokens" -> "length";
            case "tool_use" -> "tool_calls";
            default -> "stop";
        };
    }
}
