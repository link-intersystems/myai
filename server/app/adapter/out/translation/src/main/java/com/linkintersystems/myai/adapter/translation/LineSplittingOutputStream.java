package com.linkintersystems.myai.adapter.translation;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

final class LineSplittingOutputStream extends OutputStream {

    private final StreamTranslation translation;
    private final OutputStream client;
    private final ByteArrayOutputStream line = new ByteArrayOutputStream();
    private boolean closed;

    LineSplittingOutputStream(StreamTranslation translation, OutputStream client) {
        this.translation = Objects.requireNonNull(translation, "translation");
        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public void write(int b) throws IOException {
        if (b == '\n') {
            emitLine();
        } else {
            line.write(b);
        }
    }

    @Override
    public void flush() throws IOException {
        client.flush();
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        if (line.size() > 0) {
            emitLine();
        }
        translation.finish();
        client.close();
    }

    private void emitLine() throws IOException {
        String text = line.toString(StandardCharsets.UTF_8);
        line.reset();
        translation.line(text.endsWith("\r") ? text.substring(0, text.length() - 1) : text);
    }
}
