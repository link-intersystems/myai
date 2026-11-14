package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.containerfile.BrowseContainerFilesPort;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesDisabledException;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public final class ContainerFilesController {

    private final BrowseContainerFilesPort browse;

    public ContainerFilesController(BrowseContainerFilesPort browse) {
        this.browse = Objects.requireNonNull(browse, "browse");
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
}
