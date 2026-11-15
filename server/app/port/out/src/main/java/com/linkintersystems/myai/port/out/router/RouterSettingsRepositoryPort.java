package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.domain.routing.RouterSettings;

public interface RouterSettingsRepositoryPort {

    RouterSettings load();

    void save(RouterSettings settings);
}
