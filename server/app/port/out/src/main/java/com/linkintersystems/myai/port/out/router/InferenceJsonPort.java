package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.plugin.api.RequestKind;
import java.util.List;
import java.util.Optional;

public interface InferenceJsonPort {

    Optional<String> model(byte[] body);

    String routingText(RequestKind kind, byte[] body);

    byte[] withModel(byte[] body, String model);

    byte[] modelList(List<String> models);

    byte[] error(RequestKind kind, int status, String message);
}
