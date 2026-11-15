package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ImageRegistryPortMock implements ImageRegistryPort {

    private final Map<ImageRepository, List<RegistryTag>> tags = new HashMap<>();
    private final Map<ImageRepository, Map<String, ImageDigest>> digests = new HashMap<>();
    private final Map<ImageRepository, ImageRegistryException> failures = new HashMap<>();
    private final Map<ImageRepository, Integer> tagRequests = new HashMap<>();

    @Override
    public synchronized List<RegistryTag> tags(ImageRepository repository) {
        tagRequests.merge(repository, 1, Integer::sum);
        throwFailureOf(repository);
        return tags.getOrDefault(repository, List.of());
    }

    @Override
    public synchronized ImageDigest digest(ImageRepository repository, String tag) {
        throwFailureOf(repository);
        return Optional.ofNullable(digests.getOrDefault(repository, Map.of()).get(tag))
                .orElseThrow(() -> new RegistryRejectedException("No digest for " + repository + ":" + tag, 404));
    }

    public synchronized void putTags(ImageRepository repository, List<RegistryTag> repositoryTags) {
        tags.put(repository, List.copyOf(repositoryTags));
    }

    public synchronized void putDigest(ImageRepository repository, String tag, ImageDigest digest) {
        digests.computeIfAbsent(repository, ignored -> new HashMap<>()).put(tag, digest);
    }

    public synchronized void fail(ImageRepository repository, ImageRegistryException failure) {
        failures.put(repository, failure);
    }

    public synchronized void recover(ImageRepository repository) {
        failures.remove(repository);
    }

    public synchronized int tagRequests(ImageRepository repository) {
        return tagRequests.getOrDefault(repository, 0);
    }

    public synchronized void reset() {
        tags.clear();
        digests.clear();
        failures.clear();
        tagRequests.clear();
    }

    private void throwFailureOf(ImageRepository repository) {
        ImageRegistryException failure = failures.get(repository);
        if (failure != null) {
            throw failure;
        }
    }
}
