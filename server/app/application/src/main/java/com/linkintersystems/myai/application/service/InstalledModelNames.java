package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;

public interface InstalledModelNames {

    InstalledModelNames NONE = service -> List.of();

    List<String> installedModels(LlmServiceId service);
}
