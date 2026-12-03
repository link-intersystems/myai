package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.RequestKind;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class InferenceJsonPortMock implements InferenceJsonPort {

    private static final Pattern MODEL = Pattern.compile("\"model\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern CONTENT = Pattern.compile("\"content\"\\s*:\\s*\"([^\"]*)\"");

    @Override
    public Optional<String> model(byte[] body) {
        Matcher model = MODEL.matcher(text(body));
        return model.find() ? Optional.of(model.group(1)) : Optional.empty();
    }

    @Override
    public String routingText(RequestKind kind, byte[] body) {
        Matcher content = CONTENT.matcher(text(body));
        String last = "";
        while (content.find()) {
            last = content.group(1);
        }
        return last;
    }

    @Override
    public byte[] withModel(byte[] body, String model) {
        return MODEL.matcher(text(body)).replaceFirst("\"model\":\"" + model + "\"").getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] withEffort(ApiFlavor api, byte[] body, Effort effort) {
        return (text(body) + " effort " + api + " " + effort).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] modelList(ApiFlavor api, List<String> models) {
        return (api + " models " + String.join(",", models)).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] error(RequestKind kind, int status, String message) {
        return (kind + " error " + status + ": " + message).getBytes(StandardCharsets.UTF_8);
    }

    private String text(byte[] body) {
        return new String(body, StandardCharsets.UTF_8);
    }
}
