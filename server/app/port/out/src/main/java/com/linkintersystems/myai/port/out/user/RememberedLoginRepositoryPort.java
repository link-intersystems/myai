package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.RememberedLogin;
import com.linkintersystems.myai.domain.user.UserName;
import java.time.Instant;
import java.util.Optional;

public interface RememberedLoginRepositoryPort {

    void save(RememberedLogin login);

    Optional<RememberedLogin> find(String tokenHash);

    void delete(String tokenHash);

    void deleteAllOf(UserName user);

    void deleteExpiredAt(Instant now);
}
