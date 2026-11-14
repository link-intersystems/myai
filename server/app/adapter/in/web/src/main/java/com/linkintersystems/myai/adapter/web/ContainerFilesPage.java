package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesState;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesView;
import com.linkintersystems.myai.port.in.containerfile.DirectoryView;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ContainerFilesPage {

    private static final DateTimeFormatter MODIFIED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final ContainerFilesView view;

    ContainerFilesPage(ContainerFilesView view) {
        this.view = Objects.requireNonNull(view, "view");
    }

    public ContainerFilesView view() {
        return view;
    }

    public String serviceId() {
        return view.service().value();
    }

    public boolean running() {
        return view.state() == ContainerFilesState.RUNNING;
    }

    public boolean stopped() {
        return view.state() == ContainerFilesState.STOPPED;
    }

    public boolean noContainer() {
        return view.state() == ContainerFilesState.NO_CONTAINER;
    }

    public boolean notFound() {
        return view.listing() instanceof DirectoryView.NotFound;
    }

    public List<Link> breadcrumbs() {
        List<Link> crumbs = new ArrayList<>(List.of(new Link("/", directoryHref(ContainerPath.ROOT))));
        ContainerPath current = ContainerPath.ROOT;
        for (String segment : view.directory().segments()) {
            current = current.resolve(segment);
            crumbs.add(new Link(segment, directoryHref(current)));
        }
        return crumbs;
    }

    public Optional<String> parentHref() {
        return view.directory().isRoot() ? Optional.empty() : Optional.of(directoryHref(view.directory().parent()));
    }

    public String rootHref() {
        return directoryHref(ContainerPath.ROOT);
    }

    public List<Row> rows() {
        return listed().map(listed -> listed.entries().stream().map(this::row).toList()).orElse(List.of());
    }

    public boolean empty() {
        return listed().filter(listed -> listed.entries().isEmpty()).isPresent();
    }

    public boolean incomplete() {
        return listed().filter(listed -> !listed.complete()).isPresent();
    }

    public int hiddenEntries() {
        return listed().map(DirectoryView.Listed::hiddenEntries).orElse(0);
    }

    public Optional<Preview> preview() {
        return view.file().map(file -> new Preview(file.path().name(), file.preview(), file.requested(),
                directoryHref(view.directory()) + "&file=" + encoded(file.path().name()),
                "/services/" + serviceId() + "/files/download?path=" + encoded(file.path().value()), entryOf(file.path().name())));
    }

    private Optional<DirectoryView.Listed> listed() {
        return view.listing() instanceof DirectoryView.Listed listed ? Optional.of(listed) : Optional.empty();
    }

    private Optional<ContainerFileEntry> entryOf(String name) {
        return listed().flatMap(listed -> listed.entries().stream().filter(entry -> entry.name().equals(name)).findFirst());
    }

    private Row row(ContainerFileEntry entry) {
        boolean selected = view.file().filter(file -> file.path().name().equals(entry.name())).isPresent();
        String href = switch (entry.kind()) {
            case DIRECTORY -> directoryHref(view.directory().resolve(entry.name()));
            case SYMLINK -> directoryHref(view.directory().resolve(entry.linkTarget().orElse(entry.name())));
            case FILE, OTHER -> directoryHref(view.directory()) + "&file=" + encoded(entry.name());
        };
        return new Row(entry.name() + (entry.isDirectory() ? "/" : ""), entry.kind().name().toLowerCase(),
                entry.isDirectory() ? "" : new FileSize(entry.size()).text(), entry.linkTarget().orElse(""), href, selected);
    }

    private String directoryHref(ContainerPath directory) {
        return "/services/" + serviceId() + "/files?path=" + encoded(directory.value());
    }

    private String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("%2F", "/");
    }

    public record Link(String name, String href) {
    }

    public record Row(String name, String kind, String size, String linkTarget, String href, boolean selected) {
    }

    public record Preview(String name, FilePreview content, PreviewPart requested, String href, String downloadHref,
            Optional<ContainerFileEntry> entry) {

        public boolean downloadable() {
            return !(content instanceof FilePreview.Unreadable);
        }

        public Optional<String> text() {
            return content instanceof FilePreview.Text text ? Optional.of(text.content()) : Optional.empty();
        }

        public String shownSize() {
            return new FileSize(text().orElse("").getBytes(StandardCharsets.UTF_8).length).text();
        }

        public boolean truncated() {
            return content instanceof FilePreview.Text text && text.truncated();
        }

        public boolean showsHead() {
            return content instanceof FilePreview.Text text && text.part() == PreviewPart.HEAD;
        }

        public boolean headInsteadOfTail() {
            return showsHead() && requested == PreviewPart.TAIL;
        }

        public boolean binary() {
            return content instanceof FilePreview.Binary;
        }

        public boolean emptyFile() {
            return content instanceof FilePreview.Empty;
        }

        public Optional<String> unreadable() {
            return content instanceof FilePreview.Unreadable unreadable ? Optional.of(unreadable.reason()) : Optional.empty();
        }

        public String size() {
            long bytes = switch (content) {
                case FilePreview.Text text -> text.totalSize();
                case FilePreview.Binary binary -> binary.size();
                case FilePreview.Empty empty -> 0;
                case FilePreview.Unreadable unreadable -> entry.map(ContainerFileEntry::size).orElse(0L);
            };
            return new FileSize(bytes).text();
        }

        public String modified() {
            return entry.map(found -> MODIFIED.format(found.modified())).orElse("");
        }
    }
}
