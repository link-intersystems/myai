package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.containerfile.BrowseContainerFilesPort;
import com.linkintersystems.myai.port.in.containerfile.ContainerFileNotFoundException;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesDisabledException;
import com.linkintersystems.myai.port.in.containerfile.DownloadContainerFilePort;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public final class ContainerFilesController {

    private final BrowseContainerFilesPort browse;
    private final DownloadContainerFilePort download;

    public ContainerFilesController(BrowseContainerFilesPort browse, DownloadContainerFilePort download) {
        this.browse = Objects.requireNonNull(browse, "browse");
        this.download = Objects.requireNonNull(download, "download");
    }

    @GetMapping("/services/{id}/files")
    public String page(@PathVariable String id, @RequestParam(defaultValue = "/") String path,
            @RequestParam(required = false) String file, @RequestParam(name = "from-start", defaultValue = "false") boolean fromStart,
            Model model) {
        try {
            model.addAttribute("page", new ContainerFilesPage(browse.browse(new LlmServiceId(id), new ContainerPath(path),
                    Optional.ofNullable(file).filter(name -> !name.isBlank()), fromStart ? PreviewPart.HEAD : PreviewPart.TAIL)));
            return "container-files";
        } catch (ContainerFilesDisabledException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    @GetMapping("/services/{id}/files/download")
    public void download(@PathVariable String id, @RequestParam String path, HttpServletResponse response) {
        try {
            download.download(new LlmServiceId(id), new ContainerPath(path), (fileName, size) -> {
                response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
                response.setHeader(HttpHeaders.CONTENT_DISPOSITION, new AttachmentHeader(fileName).value());
                response.setContentLengthLong(size);
                return response.getOutputStream();
            });
        } catch (ContainerFilesDisabledException | ContainerFileNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }
}
