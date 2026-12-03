package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.RequestKind;
import java.util.List;
import java.util.Optional;

public interface InferenceJsonPort {

    Optional<String> model(byte[] body);

    String routingText(RequestKind kind, byte[] body);

    byte[] withModel(byte[] body, String model);

    byte[] withEffort(ApiFlavor api, byte[] body, Effort effort);

    byte[] modelList(ApiFlavor api, List<String> models);

    byte[] error(RequestKind kind, int status, String message);
}
