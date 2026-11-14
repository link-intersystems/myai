package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.user.ApiTokenHash;
import com.linkintersystems.myai.domain.user.PasswordHash;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public final class JsonUserRepositoryPortImplementor implements UserRepositoryPort {

    private static final String FILE_NAME = "users.json";

    private final OwnerOnlyDirectory directory;

    public JsonUserRepositoryPortImplementor(Path dataDirectory) {
        this.directory = new OwnerOnlyDirectory(Objects.requireNonNull(dataDirectory, "dataDirectory").resolve("secrets"));
    }

    @Override
    public synchronized List<User> findAll() {
        return all().entrySet().stream().map(entry -> entry.getValue().toUser(entry.getKey())).toList();
    }

    @Override
    public synchronized Optional<User> find(UserName name) {
        return Optional.ofNullable(all().get(name.value())).map(stored -> stored.toUser(name.value()));
    }

    @Override
    public synchronized void save(User user) {
        Map<String, StoredUser> all = new TreeMap<>(all());
        all.put(user.name().value(), new StoredUser(user.password().value(), user.role().name(), user.status().name(),
                user.apiToken().map(ApiTokenHash::value).orElse(null)));
        store(all);
    }

    @Override
    public synchronized void delete(UserName name) {
        Map<String, StoredUser> all = new TreeMap<>(all());
        all.remove(name.value());
        store(all);
    }

    private Map<String, StoredUser> all() {
        return file().read().orElse(Map.of());
    }

    private void store(Map<String, StoredUser> all) {
        directory.create();
        file().write(all);
    }

    private JsonFile<Map<String, StoredUser>> file() {
        return new JsonFile<>(directory.resolve(FILE_NAME), new TypeReference<>() {
        }, directory.fileAttribute());
    }

    record StoredUser(String password, String role, String status, String apiToken) {

        User toUser(String name) {
            return new User(new UserName(name), new PasswordHash(password), UserRole.valueOf(role), UserStatus.valueOf(status),
                    Optional.ofNullable(apiToken).map(ApiTokenHash::new));
        }
    }
}
