package com.linkintersystems.myai.application.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.containerfile.BrowseContainerFilesPort;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesDisabledException;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesState;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesView;
import com.linkintersystems.myai.port.in.containerfile.DirectoryView;
import com.linkintersystems.myai.port.in.containerfile.FileView;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerFilesPort;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.container.ContainerPathNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class BrowseContainerFilesPortImplementor implements BrowseContainerFilesPort {

    private static final Comparator<ContainerFileEntry> DIRECTORIES_FIRST_BY_NAME = Comparator
            .comparing((ContainerFileEntry entry) -> !entry.isDirectory())
            .thenComparing(ContainerFileEntry::name);

    private final LlmServiceRepositoryPort repository;
    private final ContainerRuntimePort runtime;
    private final ContainerFilesPort files;
    private final ContainerFilesSettingsRepositoryPort settings;

    public BrowseContainerFilesPortImplementor(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime,
            ContainerFilesPort files, ContainerFilesSettingsRepositoryPort settings) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.files = Objects.requireNonNull(files, "files");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public ContainerFilesView browse(LlmServiceId id, ContainerPath directory, Optional<String> file, PreviewPart part) {
        Objects.requireNonNull(directory, "directory");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(part, "part");
        LlmService service = repository.find(Objects.requireNonNull(id, "id")).orElseThrow(() -> new LlmServiceNotFoundException(id));
        ContainerFilesSettings current = enabledSettings();
        Optional<ManagedContainer> container = containerOf(service.id());
        if (container.isEmpty()) {
            return new ContainerFilesView(service.id(), service.name(), ContainerFilesState.NO_CONTAINER, directory,
                    new DirectoryView.NoContainer(), Optional.empty());
        }
        DirectoryView listing = listing(container.get(), directory, current);
        if (listing instanceof DirectoryView.NotFound && file.isEmpty() && isFile(container.get(), directory, current)) {
            return browse(id, directory.parent(), Optional.of(directory.name()), part);
        }
        return new ContainerFilesView(service.id(), service.name(), stateOf(container.get()), directory, listing,
                file.map(name -> fileView(container.get(), directory.resolve(name), part, current)));
    }

    private boolean isFile(ManagedContainer container, ContainerPath path, ContainerFilesSettings current) {
        if (path.isRoot()) {
            return false;
        }
        try {
            files.read(container, path, current.budget(), PreviewPart.HEAD, current.previewBytes());
            return true;
        } catch (ContainerPathNotFoundException e) {
            return false;
        }
    }

    private ContainerFilesSettings enabledSettings() {
        ContainerFilesSettings current = settings.load();
        if (!current.enabled()) {
            throw new ContainerFilesDisabledException();
        }
        return current;
    }

    private Optional<ManagedContainer> containerOf(LlmServiceId service) {
        return runtime.containers().stream().filter(container -> container.service().equals(service)).findFirst();
    }

    private ContainerFilesState stateOf(ManagedContainer container) {
        return container.isRunning() ? ContainerFilesState.RUNNING : ContainerFilesState.STOPPED;
    }

    private DirectoryView listing(ManagedContainer container, ContainerPath directory, ContainerFilesSettings current) {
        try {
            DirectoryListing listing = files.list(container, directory, current.budget());
            List<ContainerFileEntry> sorted = listing.entries().stream().sorted(DIRECTORIES_FIRST_BY_NAME).toList();
            List<ContainerFileEntry> shown = sorted.subList(0, Math.min(sorted.size(), current.maxEntries()));
            return new DirectoryView.Listed(shown, sorted.size() - shown.size(), listing.complete());
        } catch (ContainerPathNotFoundException e) {
            return new DirectoryView.NotFound();
        }
    }

    private FileView fileView(ManagedContainer container, ContainerPath path, PreviewPart part,
            ContainerFilesSettings current) {
        try {
            return new FileView(path, files.read(container, path, current.budget(), part, current.previewBytes()), part);
        } catch (ContainerPathNotFoundException e) {
            return new FileView(path, new FilePreview.Unreadable(e.getMessage()), part);
        }
    }
}
