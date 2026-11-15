package com.linkintersystems.myai.domain.containerfile;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PreviewDecoderTest {

    private final PreviewDecoder decoder = new PreviewDecoder();

    @Test
    void showsAWholeUtf8FileAsText() {
        FilePreview preview = decoder.preview(bytes("model loaded\nlistening on :8000\n"), PreviewPart.TAIL, 32);

        assertThat(preview).isEqualTo(new FilePreview.Text("model loaded\nlistening on :8000\n", PreviewPart.TAIL, 32, false));
    }

    @Test
    void dropsACharacterCutAtTheStartOfATail() {
        byte[] tail = bytes("°C ok");
        byte[] cut = new byte[tail.length - 1];
        System.arraycopy(tail, 1, cut, 0, cut.length);

        FilePreview preview = decoder.preview(cut, PreviewPart.TAIL, 4096);

        assertThat(preview).isEqualTo(new FilePreview.Text("C ok", PreviewPart.TAIL, 4096, true));
    }

    @Test
    void dropsACharacterCutAtTheEndOfAHead() {
        byte[] head = bytes("ok °");
        byte[] cut = new byte[head.length - 1];
        System.arraycopy(head, 0, cut, 0, cut.length);

        FilePreview preview = decoder.preview(cut, PreviewPart.HEAD, 4096);

        assertThat(preview).isEqualTo(new FilePreview.Text("ok ", PreviewPart.HEAD, 4096, true));
    }

    @Test
    void treatsNulBytesOrInvalidUtf8AsBinary() {
        assertThat(decoder.preview(new byte[] {'G', 'G', 'U', 'F', 0, 3}, PreviewPart.TAIL, 6)).isEqualTo(new FilePreview.Binary(6));
        assertThat(decoder.preview(new byte[] {'a', (byte) 0xff, 'b'}, PreviewPart.TAIL, 3)).isEqualTo(new FilePreview.Binary(3));
    }

    @Test
    void anEmptyFileIsEmpty() {
        assertThat(decoder.preview(new byte[0], PreviewPart.TAIL, 0)).isEqualTo(new FilePreview.Empty());
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
