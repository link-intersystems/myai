package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class OciTagListing {

    private static final int PAGE_SIZE = 1000;

    private final RegistryRequests requests;

    OciTagListing(RegistryRequests requests) {
        this.requests = Objects.requireNonNull(requests, "requests");
    }

    List<RegistryTag> tags(URI registryApi, ImageRepository repository) {
        List<RegistryTag> tags = new ArrayList<>();
        Optional<URI> page = Optional.of(registryApi.resolve("/v2/" + repository.path() + "/tags/list?n=" + PAGE_SIZE));
        Optional<String> token = Optional.empty();
        while (page.isPresent()) {
            RegistryAnswer answer = requests.get(page.get(), token);
            requests.body(answer).path("tags").forEach(tag -> tags.add(new RegistryTag(tag.asText(), Optional.empty())));
            token = answer.token();
            page = new NextLink(answer.response().headers().firstValue("Link")).resolvedAgainst(page.get());
        }
        return List.copyOf(tags);
    }
}
