package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;

public interface ContainerFilesPort {

    DirectoryListing list(ManagedContainer container, ContainerPath directory, ReadBudget budget);

    FilePreview read(ManagedContainer container, ContainerPath file, ReadBudget budget, PreviewPart part, int bytes);

    void download(ManagedContainer container, ContainerPath file, FileSink sink);
}
