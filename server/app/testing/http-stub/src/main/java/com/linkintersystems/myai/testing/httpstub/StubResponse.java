package com.linkintersystems.myai.testing.httpstub;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public sealed interface StubResponse {

    int status();

    Map<String, String> headers();

    StubResponse withHeader(String name, String value);

    void writeTo(OutputStream output, boolean headOnly) throws IOException;

    record Fixed(int status, Map<String, String> headers, String body) implements StubResponse {

        public Fixed {
            headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
            Objects.requireNonNull(body, "body");
        }

        public Fixed(int status) {
            this(status, Map.of(), "");
        }

        @Override
        public Fixed withHeader(String name, String value) {
            return new Fixed(status, new ResponseHead(status, headers).headersWith(name, value), body);
        }

        @Override
        public void writeTo(OutputStream output, boolean headOnly) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            new ResponseHead(status, headers).writeTo(output, "Content-Length: " + bytes.length);
            if (!headOnly) {
                output.write(bytes);
            }
            output.flush();
        }
    }

    record Chunked(int status, Map<String, String> headers, List<String> chunks) implements StubResponse {

        public Chunked {
            headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
            chunks = List.copyOf(Objects.requireNonNull(chunks, "chunks"));
        }

        @Override
        public Chunked withHeader(String name, String value) {
            return new Chunked(status, new ResponseHead(status, headers).headersWith(name, value), chunks);
        }

        @Override
        public void writeTo(OutputStream output, boolean headOnly) throws IOException {
            new ResponseHead(status, headers).writeTo(output, "Transfer-Encoding: chunked");
            if (!headOnly) {
                for (String chunk : chunks) {
                    writeChunk(output, chunk.getBytes(StandardCharsets.UTF_8));
                }
                writeChunk(output, new byte[0]);
            }
            output.flush();
        }

        private void writeChunk(OutputStream output, byte[] chunk) throws IOException {
            output.write((Integer.toHexString(chunk.length) + "\r\n").getBytes(StandardCharsets.ISO_8859_1));
            output.write(chunk);
            output.write("\r\n".getBytes(StandardCharsets.ISO_8859_1));
            output.flush();
        }
    }
}
