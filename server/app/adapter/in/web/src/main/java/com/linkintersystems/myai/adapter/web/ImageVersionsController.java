package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.image.BrowseImageVersionsPort;
import com.linkintersystems.myai.port.in.image.ImageVersionsUnavailableException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class ImageVersionsController {

    private final BrowseImageVersionsPort versions;

    public ImageVersionsController(BrowseImageVersionsPort versions) {
        this.versions = Objects.requireNonNull(versions, "versions");
    }

    @GetMapping("/services/{id}/image-versions")
    public ImageVersionsJson versions(@PathVariable String id) {
        return new ImageVersionsJson(versions.versions(new LlmServiceId(id)));
    }

    @GetMapping("/services/{id}/image-versions/digest")
    public ResponseEntity<Map<String, String>> digest(@PathVariable String id, @RequestParam String tag) {
        return versions.digestOf(new LlmServiceId(id), tag).map(digest -> ResponseEntity.ok(Map.of("digest", digest)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "The registry did not tell the digest")));
    }

    @ExceptionHandler({LlmServiceNotFoundException.class, ImageVersionsUnavailableException.class, IllegalArgumentException.class})
    public ResponseEntity<Map<String, String>> unavailable(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
    }
}
