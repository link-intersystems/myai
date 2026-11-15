package com.linkintersystems.myai.port.out.router;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ForwardingPortMock implements ForwardingPort {

    private final List<ForwardedRequest> forwarded = new ArrayList<>();
    private int status = 200;
    private String body = "{\"ok\":true}";
    private Map<String, String> headers = Map.of("Content-Type", "application/json");

    @Override
    public synchronized void forward(ForwardedRequest request, UpstreamResponse response) throws IOException {
        forwarded.add(request);
        try (OutputStream out = response.start(status, headers)) {
            for (String chunk : body.split("(?<=\n)")) {
                out.write(chunk.getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        }
    }

    public synchronized void respond(int status, Map<String, String> headers, String body) {
        this.status = status;
        this.headers = Map.copyOf(headers);
        this.body = body;
    }

    public synchronized List<ForwardedRequest> forwarded() {
        return List.copyOf(forwarded);
    }
}
