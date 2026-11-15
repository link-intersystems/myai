package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.WebInterfaceLink;
import com.linkintersystems.myai.port.in.service.WebInterfaceRequest;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ForwardWebInterfacePortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final ForwardingPortMock forwarding = new ForwardingPortMock();
    private final ForwardWebInterfacePortImplementor webInterfaces = new ForwardWebInterfacePortImplementor(
            new ServiceEndpoints(fixture.repository, fixture.types, fixture.devices, fixture.secrets, fixture.runtime), forwarding);
    private final LlmServiceId service = fixture.createService("Strata");
    private final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private int status;
    private Map<String, String> answeredHeaders = Map.of();

    @Test
    void forwardsToTheExportedWebInterfaceOfTheRunningServiceWithItsCredentials() throws IOException {
        export("ui");
        fixture.lifecycle().start(service, ConflictResolution.ASK);

        forward("/app.js?v=1", Map.of("Host", "myai.lan", "Accept", "text/html", "Authorization", "Bearer client"));

        ForwardedRequest forwarded = forwarding.forwarded().getFirst();
        assertThat(forwarded.uri()).isEqualTo(URI.create("http://c1:8000/ui/app.js?v=1"));
        assertThat(forwarded.headers()).containsExactlyInAnyOrderEntriesOf(Map.of("Accept", "text/html", "Authorization", "Bearer s3cret"));
        assertThat(status).isEqualTo(200);
        assertThat(answeredHeaders).doesNotContainKey("X-Frame-Options");
        forwarding.respond(200, Map.of("X-Frame-Options", "DENY"), "<html>");
        forward("/", Map.of());
        assertThat(answeredHeaders).containsEntry("X-Frame-Options", "SAMEORIGIN");
        assertThat(fixture.list().services()).singleElement().satisfies(summary -> assertThat(summary.webInterfaces()).extracting(WebInterfaceLink::name).containsExactly("ui"));
    }

    @Test
    void answersUnavailableWhenTheWebInterfaceIsNotExportedOrTheServiceIsStopped() throws IOException {
        fixture.lifecycle().start(service, ConflictResolution.ASK);
        forward("/", Map.of());
        assertThat(status).isEqualTo(503);
        assertThat(body.toString(StandardCharsets.UTF_8)).isEqualTo("Strata exports no such web interface");

        export("ui");
        fixture.lifecycle().stop(service);
        body.reset();
        forward("/", Map.of());

        assertThat(status).isEqualTo(503);
        assertThat(body.toString(StandardCharsets.UTF_8)).isEqualTo("Strata is not running");
        assertThat(forwarding.forwarded()).isEmpty();
        assertThat(fixture.list().services()).singleElement().satisfies(summary -> assertThat(summary.webInterfaces()).isEmpty());
    }

    @Test
    void forwardsAWebInterfaceOnItsOwnPortOnlyWhileItIsExported() throws IOException {
        export("admin");
        fixture.lifecycle().start(service, ConflictResolution.ASK);

        forward("admin", "/login", Map.of());
        forward("ui", "/", Map.of());

        assertThat(forwarding.forwarded()).extracting(ForwardedRequest::uri).containsExactly(URI.create("http://c1:9000/login"));
        assertThat(status).isEqualTo(503);
    }

    @Test
    void forwardsByUrlNameToTheRunningOneOfTheServicesSharingIt() throws IOException {
        LlmServiceId replacement = fixture.createService("Strata new");
        fixture.reachableAs(service, "strata");
        fixture.reachableAs(replacement, "strata");
        export("ui");
        fixture.edit().submit(replacement, new LlmServiceChanges(new LlmServiceName("Strata new"), Set.of(),
                Map.of("context", List.of("4096")), Optional.empty(), Optional.of(Set.of("ui"))));
        fixture.lifecycle().start(service, ConflictResolution.ASK);
        fixture.lifecycle().start(replacement, ConflictResolution.STOP_SAME_URL_NAME);

        forwardTo("strata", "ui", "/");

        assertThat(forwarding.forwarded()).extracting(ForwardedRequest::uri).containsExactly(URI.create("http://c2:8000/ui/"));
    }

    private void export(String name) {
        fixture.edit().submit(service, new LlmServiceChanges(new LlmServiceName("Strata"), Set.of(),
                Map.of("context", List.of("4096"), "token", List.of("s3cret")), Optional.empty(), Optional.of(Set.of(name))));
    }

    private void forward(String path, Map<String, String> headers) throws IOException {
        forward("ui", path, headers);
    }

    private void forward(String name, String path, Map<String, String> headers) throws IOException {
        forwardTo(service.value(), name, path, headers);
    }

    private void forwardTo(String urlSegment, String name, String path) throws IOException {
        forwardTo(urlSegment, name, path, Map.of());
    }

    private void forwardTo(String urlSegment, String name, String path, Map<String, String> headers) throws IOException {
        webInterfaces.forward(new WebInterfaceRequest(urlSegment, name, "GET", path, headers, new byte[0]), (code, answered) -> {
            status = code;
            answeredHeaders = answered;
            return body;
        });
    }
}
