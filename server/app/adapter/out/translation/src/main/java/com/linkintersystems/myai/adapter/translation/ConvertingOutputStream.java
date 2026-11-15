package com.linkintersystems.myai.adapter.translation;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;
import java.util.function.UnaryOperator;

final class ConvertingOutputStream extends OutputStream {

    private final UnaryOperator<byte[]> conversion;
    private final OutputStream client;
    private final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private boolean closed;

    ConvertingOutputStream(UnaryOperator<byte[]> conversion, OutputStream client) {
        this.conversion = Objects.requireNonNull(conversion, "conversion");
        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public void write(int b) {
        body.write(b);
    }

    @Override
    public void write(byte[] bytes, int offset, int length) {
        body.write(bytes, offset, length);
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        client.write(conversion.apply(body.toByteArray()));
        client.close();
    }
}
