package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.port.out.registry.RegistryRejectedException;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;

final class OciDigestLookup {

    private static final String MANIFEST_TYPES = String.join(", ",
            "application/vnd.oci.image.index.v1+json",
            "application/vnd.docker.distribution.manifest.list.v2+json",
            "application/vnd.oci.image.manifest.v1+json",
            "application/vnd.docker.distribution.manifest.v2+json");

    private final RegistryRequests requests;

    OciDigestLookup(RegistryRequests requests) {
        this.requests = Objects.requireNonNull(requests, "requests");
    }

    ImageDigest digest(URI registryApi, ImageRepository repository, String tag) {
        URI manifest = registryApi.resolve("/v2/" + repository.path() + "/manifests/" + tag);
        RegistryAnswer answer = requests.head(manifest, Optional.empty(), "Accept", MANIFEST_TYPES);
        return answer.response().headers().firstValue("Docker-Content-Digest").map(ImageDigest::new)
                .orElseThrow(() -> new RegistryRejectedException("No digest for " + repository + ":" + tag, answer.response().statusCode()));
    }
}
