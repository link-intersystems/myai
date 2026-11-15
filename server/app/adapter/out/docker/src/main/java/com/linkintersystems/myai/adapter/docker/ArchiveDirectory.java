package com.linkintersystems.myai.adapter.docker;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;

final class ArchiveDirectory {

    private static final String SEPARATOR = "/";

    private final ArchiveResponse response;

    ArchiveDirectory(ArchiveResponse response) {
        this.response = Objects.requireNonNull(response, "response");
    }

    DirectoryListing entries(ReadBudget budget) throws IOException {
        BudgetedStream stream = new BudgetedStream(response.tar(), budget);
        List<ContainerFileEntry> entries = new ArrayList<>();
        try (TarArchiveInputStream tar = new TarArchiveInputStream(stream)) {
            TarArchiveEntry directory = tar.getNextEntry();
            if (directory == null) {
                return new DirectoryListing(entries, true);
            }
            String prefix = withTrailingSeparator(directory.getName());
            for (TarArchiveEntry entry = tar.getNextEntry(); entry != null; entry = tar.getNextEntry()) {
                childOf(prefix, entry).ifPresent(entries::add);
            }
            return new DirectoryListing(entries, true);
        } catch (IOException e) {
            if (stream.exhausted()) {
                return new DirectoryListing(entries, false);
            }
            throw e;
        }
    }

    private Optional<ContainerFileEntry> childOf(String prefix, TarArchiveEntry entry) {
        if (!entry.getName().startsWith(prefix)) {
            return Optional.empty();
        }
        String name = withoutTrailingSeparator(entry.getName().substring(prefix.length()));
        if (name.isEmpty() || name.contains(SEPARATOR)) {
            return Optional.empty();
        }
        return Optional.of(new ContainerFileEntry(name, kindOf(entry), entry.isFile() ? entry.getSize() : 0,
                entry.getModTime().toInstant(), entry.isSymbolicLink() ? Optional.of(entry.getLinkName()) : Optional.empty()));
    }

    private ContainerFileKind kindOf(TarArchiveEntry entry) {
        if (entry.isDirectory()) {
            return ContainerFileKind.DIRECTORY;
        }
        if (entry.isSymbolicLink()) {
            return ContainerFileKind.SYMLINK;
        }
        return entry.isFile() ? ContainerFileKind.FILE : ContainerFileKind.OTHER;
    }

    private String withTrailingSeparator(String name) {
        return name.endsWith(SEPARATOR) ? name : name + SEPARATOR;
    }

    private String withoutTrailingSeparator(String name) {
        return name.endsWith(SEPARATOR) ? name.substring(0, name.length() - 1) : name;
    }
}
