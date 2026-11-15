package com.linkintersystems.myai.port.in.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Optional;

public interface BrowseContainerFilesPort {

    ContainerFilesView browse(LlmServiceId service, ContainerPath directory, Optional<String> file, PreviewPart part);
}
