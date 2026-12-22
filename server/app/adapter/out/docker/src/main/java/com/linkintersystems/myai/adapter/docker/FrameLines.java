package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.StreamType;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class FrameLines {

    private static final byte LINE_FEED = '\n';
    private static final byte CARRIAGE_RETURN = '\r';

    private final Map<StreamType, ByteArrayOutputStream> partials = new EnumMap<>(StreamType.class);
    private final Map<StreamType, Boolean> afterCarriageReturn = new EnumMap<>(StreamType.class);

    List<String> read(Frame frame) {
        StreamType stream = frame.getStreamType();
        ByteArrayOutputStream partial = partials.computeIfAbsent(stream, ignored -> new ByteArrayOutputStream());
        List<String> lines = new ArrayList<>();
        for (byte character : frame.getPayload()) {
            boolean joinsCarriageReturn = character == LINE_FEED && afterCarriageReturn.getOrDefault(stream, false);
            afterCarriageReturn.put(stream, character == CARRIAGE_RETURN);
            if (joinsCarriageReturn) {
                continue;
            }
            if (character == LINE_FEED || character == CARRIAGE_RETURN) {
                lines.add(taken(partial));
            } else {
                partial.write(character);
            }
        }
        return lines;
    }

    List<String> rest() {
        List<String> lines = partials.values().stream().filter(partial -> partial.size() > 0).map(this::taken).toList();
        partials.clear();
        return lines;
    }

    private String taken(ByteArrayOutputStream partial) {
        String line = partial.toString(StandardCharsets.UTF_8);
        partial.reset();
        return line;
    }
}
