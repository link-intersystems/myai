package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class ApiTranslationPortMock implements ApiTranslationPort {

    @Override
    public byte[] request(ApiFlavor client, ApiFlavor service, byte[] body) {
        if (!new String(body, StandardCharsets.UTF_8).startsWith("{")) {
            throw new IllegalArgumentException("no JSON object");
        }
        return (client + "->" + service + " " + new String(body, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public UpstreamResponse response(ApiFlavor client, ApiFlavor service, UpstreamResponse clientResponse) {
        return (status, headers) -> {
            OutputStream out = clientResponse.start(status, headers);
            out.write((service + "->" + client + " ").getBytes(StandardCharsets.UTF_8));
            return out;
        };
    }
}
