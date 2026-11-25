package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.plugin.api.AgentPlugin;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.Conversation;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.plugin.api.Part;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import com.linkintersystems.myai.plugin.api.ThreadIdProvider;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class FakeAgentPlugin implements AgentPlugin {

    @Override
    public List<AgentSupport> agentSupports() {
        return List.of(new LineAgent(), new FallbackAgent());
    }

    private static List<Message> lines(byte[] body, String role) {
        List<Message> messages = new ArrayList<>();
        for (String line : new String(body, StandardCharsets.UTF_8).split("\n")) {
            if (!line.isBlank()) {
                messages.add(new Message(role, List.of(new Part.Text(line))));
            }
        }
        return messages;
    }

    private static final class LineAgent implements AgentSupport {

        @Override
        public TypeId id() {
            return new TypeId("line-agent");
        }

        @Override
        public String displayName() {
            return "Line agent";
        }

        @Override
        public boolean recognizes(AgentRequest request) {
            return request.header("x-agent").filter("line"::equals).isPresent();
        }

        @Override
        public SessionIdProvider sessionIds() {
            return request -> request.header("x-session");
        }

        @Override
        public Optional<ThreadIdProvider> threadIds() {
            return Optional.of(request -> request.header("x-thread"));
        }

        @Override
        public ConversationExtractor conversations() {
            return exchange -> {
                List<Message> messages = new ArrayList<>(lines(exchange.request().body(), "user"));
                messages.addAll(lines(exchange.response(), "assistant"));
                return new Conversation(messages, Map.of("lines", String.valueOf(messages.size())));
            };
        }
    }

    private static final class FallbackAgent implements AgentSupport {

        @Override
        public TypeId id() {
            return new TypeId("fallback-agent");
        }

        @Override
        public String displayName() {
            return "Fallback agent";
        }

        @Override
        public boolean recognizes(AgentRequest request) {
            return true;
        }

        @Override
        public boolean fallback() {
            return true;
        }

        @Override
        public SessionIdProvider sessionIds() {
            return SessionIdProvider.NONE;
        }

        @Override
        public ConversationExtractor conversations() {
            return exchange -> new Conversation(lines(exchange.request().body(), "user"), Map.of());
        }
    }
}
