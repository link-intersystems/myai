package com.linkintersystems.myai.port.in.image;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Optional;

public interface BrowseImageVersionsPort {

    ImageVersionsView versions(LlmServiceId service);

    Optional<String> digestOf(LlmServiceId service, String tag);
}
