package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewDecoder;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ContainerFilesPortMock implements ContainerFilesPort {

    private final Map<String, DirectoryListing> directories = new HashMap<>();
    private final Map<String, byte[]> files = new HashMap<>();
    private final Set<String> tailsBeyondBudget = new HashSet<>();

    @Override
    public synchronized DirectoryListing list(ManagedContainer container, ContainerPath directory, ReadBudget budget) {
        DirectoryListing listing = directories.get(key(container.containerId(), directory));
        if (listing == null) {
            throw new ContainerPathNotFoundException(directory);
        }
        return listing;
    }

    @Override
    public synchronized FilePreview read(ManagedContainer container, ContainerPath file, ReadBudget budget,
            PreviewPart part, int bytes) {
        String key = key(container.containerId(), file);
        byte[] content = files.get(key);
        if (content == null) {
            throw new ContainerPathNotFoundException(file);
        }
        PreviewPart read = tailsBeyondBudget.contains(key) ? PreviewPart.HEAD : part;
        int length = Math.min(bytes, content.length);
        byte[] shown = read == PreviewPart.HEAD ? Arrays.copyOf(content, length)
                : Arrays.copyOfRange(content, content.length - length, content.length);
        return new PreviewDecoder().preview(shown, read, content.length);
    }

    @Override
    public void download(ManagedContainer container, ContainerPath file, FileSink sink) {
        byte[] content;
        synchronized (this) {
            content = files.get(key(container.containerId(), file));
        }
        if (content == null) {
            throw new ContainerPathNotFoundException(file);
        }
        try (OutputStream out = sink.open(file.name(), content.length)) {
            out.write(content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized void putDirectory(String containerId, ContainerPath directory, DirectoryListing listing) {
        directories.put(key(containerId, directory), listing);
    }

    public synchronized void putFile(String containerId, ContainerPath file, byte[] content) {
        files.put(key(containerId, file), content.clone());
    }

    public synchronized void putFileWhoseTailIsBeyondTheBudget(String containerId, ContainerPath file, byte[] content) {
        putFile(containerId, file, content);
        tailsBeyondBudget.add(key(containerId, file));
    }

    private String key(String containerId, ContainerPath path) {
        return containerId + ":" + path.value();
    }
}
