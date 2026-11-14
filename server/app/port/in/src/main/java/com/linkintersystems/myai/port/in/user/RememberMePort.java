package com.linkintersystems.myai.port.in.user;

import com.linkintersystems.myai.domain.user.RememberMeSettings;
import java.util.Optional;

public interface RememberMePort {

    String remember(String name);

    Optional<RecalledLogin> recall(String token);

    void forget(String token);

    RememberMeSettings settings();

    void change(RememberMeSettings settings);
}
