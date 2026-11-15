package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class DockerHubTagListing {

    private static final int PAGE_SIZE = 100;

    private final RegistryRequests requests;

    DockerHubTagListing(RegistryRequests requests) {
        this.requests = Objects.requireNonNull(requests, "requests");
    }

    List<RegistryTag> tags(URI hubApi, ImageRepository repository) {
        List<RegistryTag> tags = new ArrayList<>();
        Optional<URI> page = Optional.of(firstPage(hubApi, repository));
        Optional<String> token = requests.dockerHubToken(hubApi);
        while (page.isPresent()) {
            JsonNode body = requests.body(requests.get(page.get(), token));
            body.path("results").forEach(result -> tags.add(tag(result)));
            page = nextPage(body);
        }
        return List.copyOf(tags);
    }

    private URI firstPage(URI hubApi, ImageRepository repository) {
        String[] namespaceAndName = repository.path().split("/");
        if (namespaceAndName.length != 2) {
            throw new IllegalArgumentException("Not a Docker Hub repository: " + repository);
        }
        return hubApi.resolve("/v2/namespaces/" + namespaceAndName[0] + "/repositories/" + namespaceAndName[1] + "/tags?page_size=" + PAGE_SIZE);
    }

    private RegistryTag tag(JsonNode result) {
        return new RegistryTag(result.path("name").asText(), lastPushed(result.path("tag_last_pushed")));
    }

    private Optional<Instant> lastPushed(JsonNode value) {
        if (!value.isTextual()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Instant.parse(value.asText()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private Optional<URI> nextPage(JsonNode body) {
        JsonNode next = body.path("next");
        return next.isTextual() && !next.asText().isBlank() ? Optional.of(URI.create(next.asText())) : Optional.empty();
    }
}
