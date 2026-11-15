package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import org.junit.jupiter.api.Test;

class RouterClientsComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final AuthenticateServicePortImplementor authentication =
            new AuthenticateServicePortImplementor(fixture.routerClients, fixture.repository);

    @Test
    void acceptsOnlyTheUnforgedTokenOfAnExistingService() {
        LlmServiceId service = fixture.createService("Open WebUI");
        FakeRouterClientSpec client = new FakeRouterClientSpec();
        ContainerSpec spec = fixture.routerClients.withRouterAccess(client.spec(), client, client.config(service));
        String token = spec.environment().get("TOKEN");

        assertThat(spec.environment()).containsEntry("OWN", "kept").containsEntry("URL", "http://myai:8080/router");

        assertThat(token).startsWith("myai_svc_" + service.value() + "_");
        assertThat(authentication.accepts(token)).isTrue();
        assertThat(authentication.accepts(token.substring(0, token.length() - 1) + "0")).isFalse();
        assertThat(authentication.accepts("myai_svc_unknown_" + "0".repeat(64))).isFalse();
        assertThat(new AuthenticateServicePortImplementor(new RouterClients(() -> new byte[]{1, 2, 3}, "http://myai:8080/router"),
                fixture.repository).accepts(token)).as("another key").isFalse();

        fixture.remove().remove(service);

        assertThat(authentication.accepts(token)).isFalse();
    }
}
