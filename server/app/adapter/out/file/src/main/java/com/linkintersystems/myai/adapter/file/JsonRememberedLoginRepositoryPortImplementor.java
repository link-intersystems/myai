package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.user.RememberedLogin;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class JsonRememberedLoginRepositoryPortImplementor implements RememberedLoginRepositoryPort {

    private static final String FILE_NAME = "remembered-logins.json";

    private final OwnerOnlyDirectory directory;

    public JsonRememberedLoginRepositoryPortImplementor(Path dataDirectory) {
        this.directory = new OwnerOnlyDirectory(Objects.requireNonNull(dataDirectory, "dataDirectory").resolve("secrets"));
    }

    @Override
    public synchronized void save(RememberedLogin login) {
        Map<String, StoredLogin> all = new LinkedHashMap<>(all());
        all.put(login.tokenHash(), new StoredLogin(login.user().value(), login.expiresAt().toString()));
        store(all);
    }

    @Override
    public synchronized Optional<RememberedLogin> find(String tokenHash) {
        return Optional.ofNullable(all().get(tokenHash)).map(stored -> stored.toLogin(tokenHash));
    }

    @Override
    public synchronized void delete(String tokenHash) {
        removeIf(entry -> entry.getKey().equals(tokenHash));
    }

    @Override
    public synchronized void deleteAllOf(UserName user) {
        removeIf(entry -> entry.getValue().user().equals(user.value()));
    }

    @Override
    public synchronized void deleteExpiredAt(Instant now) {
        removeIf(entry -> entry.getValue().toLogin(entry.getKey()).isExpiredAt(now));
    }

    private void removeIf(Predicate<Map.Entry<String, StoredLogin>> condition) {
        Map<String, StoredLogin> all = new LinkedHashMap<>(all());
        if (all.entrySet().removeIf(condition)) {
            store(all);
        }
    }

    private Map<String, StoredLogin> all() {
        return file().read().orElse(Map.of());
    }

    private void store(Map<String, StoredLogin> all) {
        directory.create();
        file().write(all);
    }

    private JsonFile<Map<String, StoredLogin>> file() {
        return new JsonFile<>(directory.resolve(FILE_NAME), new TypeReference<>() {
        }, directory.fileAttribute());
    }

    record StoredLogin(String user, String expiresAt) {

        RememberedLogin toLogin(String tokenHash) {
            return new RememberedLogin(tokenHash, new UserName(user), Instant.parse(expiresAt));
        }
    }
}
