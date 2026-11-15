package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ServicePanelPort {

    Optional<String> panel(LlmServiceId id);

    Optional<String> summary(LlmServiceId id);

    PanelActionOutcome act(LlmServiceId id, String action, Map<String, List<String>> form);
}
