package com.linkintersystems.myai.port.in.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.user.UserName;
import java.util.List;

public interface ModelManagerPort {

    boolean isAvailable(LlmServiceId service);

    ModelManagerView open(LlmServiceId service);

    ModelManagerView status(LlmServiceId service);

    List<String> installedModels(LlmServiceId service);

    ModelOperationOutcome install(LlmServiceId service, String model, UserName by);

    ModelOperationOutcome remove(LlmServiceId service, String model, boolean confirmed, UserName by);

    void cancel(LlmServiceId service, ModelOperationId operation);

    void dismiss(LlmServiceId service, ModelOperationId operation);
}
