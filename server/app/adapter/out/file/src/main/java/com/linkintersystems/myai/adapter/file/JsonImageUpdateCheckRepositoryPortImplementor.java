package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.image.ImageUpdateFailure;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class JsonImageUpdateCheckRepositoryPortImplementor implements ImageUpdateCheckRepositoryPort {

    private static final String FILE_NAME = "image-update-checks.json";

    private final Path dataDirectory;

    public JsonImageUpdateCheckRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized List<ImageUpdateCheck> findAll() {
        return stored().entrySet().stream().map(entry -> checkOf(entry.getKey(), entry.getValue())).toList();
    }

    @Override
    public synchronized Optional<ImageUpdateCheck> find(LlmServiceId service) {
        return Optional.ofNullable(stored().get(service.value())).map(check -> checkOf(service.value(), check));
    }

    @Override
    public synchronized void save(ImageUpdateCheck check) {
        Map<String, StoredCheck> checks = stored();
        checks.put(check.service().value(), storedOf(check));
        file().write(checks);
    }

    @Override
    public synchronized void delete(LlmServiceId service) {
        Map<String, StoredCheck> checks = stored();
        if (checks.remove(service.value()) != null) {
            file().write(checks);
        }
    }

    private Map<String, StoredCheck> stored() {
        return new LinkedHashMap<>(file().read().orElse(Map.of()));
    }

    private StoredCheck storedOf(ImageUpdateCheck check) {
        List<StoredTag> tags = check.tags().stream()
                .map(tag -> new StoredTag(tag.name(), tag.published().map(Instant::toString).orElse(null))).toList();
        Map<String, String> digests = new LinkedHashMap<>();
        check.digests().forEach((tag, digest) -> digests.put(tag, digest.value()));
        StoredFailure failure = check.failure().map(reason -> new StoredFailure(reason.reason(), reason.at().toString(),
                reason.retryAt().map(Instant::toString).orElse(null), reason.credentialRejected() ? Boolean.TRUE : null)).orElse(null);
        return new StoredCheck(check.repository().registry(), check.repository().path(), check.attemptedAt().toString(), tags,
                digests, failure);
    }

    private ImageUpdateCheck checkOf(String service, StoredCheck stored) {
        List<RegistryTag> tags = stored.tags().stream()
                .map(tag -> new RegistryTag(tag.name(), Optional.ofNullable(tag.published()).map(Instant::parse))).toList();
        Map<String, ImageDigest> digests = new LinkedHashMap<>();
        stored.digests().forEach((tag, digest) -> digests.put(tag, new ImageDigest(digest)));
        Optional<ImageUpdateFailure> failure = Optional.ofNullable(stored.failure()).map(reason -> new ImageUpdateFailure(
                reason.reason(), Instant.parse(reason.at()), Optional.ofNullable(reason.retryAt()).map(Instant::parse),
                Boolean.TRUE.equals(reason.credentialRejected())));
        return new ImageUpdateCheck(new LlmServiceId(service), new ImageRepository(stored.registry(), stored.path()),
                Instant.parse(stored.attemptedAt()), tags, digests, failure);
    }

    private JsonFile<Map<String, StoredCheck>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    private record StoredCheck(String registry, String path, String attemptedAt, List<StoredTag> tags, Map<String, String> digests,
            StoredFailure failure) {

        private StoredCheck {
            tags = Objects.requireNonNullElse(tags, List.of());
            digests = Objects.requireNonNullElse(digests, Map.of());
        }
    }

    private record StoredTag(String name, String published) {
    }

    private record StoredFailure(String reason, String at, String retryAt, Boolean credentialRejected) {
    }
}
