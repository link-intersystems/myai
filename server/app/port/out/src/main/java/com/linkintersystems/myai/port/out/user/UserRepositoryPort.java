package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import java.util.List;
import java.util.Optional;

public interface UserRepositoryPort {

    List<User> findAll();

    Optional<User> find(UserName name);

    void save(User user);

    void delete(UserName name);
}
