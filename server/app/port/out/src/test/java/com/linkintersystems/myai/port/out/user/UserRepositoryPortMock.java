package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class UserRepositoryPortMock implements UserRepositoryPort {

    private final Map<UserName, User> users = new TreeMap<>();

    @Override
    public synchronized List<User> findAll() {
        return List.copyOf(users.values());
    }

    @Override
    public synchronized Optional<User> find(UserName name) {
        return Optional.ofNullable(users.get(name));
    }

    @Override
    public synchronized void save(User user) {
        users.put(user.name(), user);
    }

    @Override
    public synchronized void delete(UserName name) {
        users.remove(name);
    }
}
