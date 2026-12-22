package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.StreamType;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class FrameLinesTest {

    private final FrameLines lines = new FrameLines();

    @Test
    void joinsALineSplitAcrossFrames() {
        assertThat(lines.read(frame(StreamType.STDOUT, "{\"models\":[1,"))).isEmpty();

        assertThat(lines.read(frame(StreamType.STDOUT, "2]}\nnext"))).containsExactly("{\"models\":[1,2]}");
        assertThat(lines.rest()).containsExactly("next");
    }

    @Test
    void keepsTheStreamsApartAndEndsLinesAtCarriageReturnsOnce() {
        lines.read(frame(StreamType.STDOUT, "out"));

        assertThat(lines.read(frame(StreamType.STDERR, "err\r\n\r\n"))).containsExactly("err", "");
        assertThat(lines.read(frame(StreamType.STDOUT, "put\rprogress\n"))).containsExactly("output", "progress");
    }

    @Test
    void decodesACharacterSplitAcrossFrames() {
        byte[] umlaut = "ü\n".getBytes(StandardCharsets.UTF_8);

        lines.read(new Frame(StreamType.STDOUT, Arrays.copyOfRange(umlaut, 0, 1)));

        assertThat(lines.read(new Frame(StreamType.STDOUT, Arrays.copyOfRange(umlaut, 1, umlaut.length)))).containsExactly("ü");
    }

    private Frame frame(StreamType stream, String text) {
        return new Frame(stream, text.getBytes(StandardCharsets.UTF_8));
    }
}
