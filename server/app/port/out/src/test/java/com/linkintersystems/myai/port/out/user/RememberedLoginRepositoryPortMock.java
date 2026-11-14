package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.RememberedLogin;
import com.linkintersystems.myai.domain.user.UserName;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RememberedLoginRepositoryPortMock implements RememberedLoginRepositoryPort {

    private final Map<String, RememberedLogin> logins = new LinkedHashMap<>();

    @Override
    public synchronized void save(RememberedLogin login) {
        logins.put(login.tokenHash(), login);
    }

    @Override
    public synchronized Optional<RememberedLogin> find(String tokenHash) {
        return Optional.ofNullable(logins.get(tokenHash));
    }

    @Override
    public synchronized void delete(String tokenHash) {
        logins.remove(tokenHash);
    }

    @Override
    public synchronized void deleteAllOf(UserName user) {
        logins.values().removeIf(login -> login.user().equals(user));
    }

    @Override
    public synchronized void deleteExpiredAt(Instant now) {
        logins.values().removeIf(login -> login.isExpiredAt(now));
    }

    public synchronized List<RememberedLogin> logins() {
        return List.copyOf(logins.values());
    }
}
