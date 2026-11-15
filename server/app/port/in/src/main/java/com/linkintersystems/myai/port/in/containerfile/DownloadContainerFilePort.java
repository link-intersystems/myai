package com.linkintersystems.myai.port.in.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface DownloadContainerFilePort {

    void download(LlmServiceId service, ContainerPath file, DownloadSink sink);
}
