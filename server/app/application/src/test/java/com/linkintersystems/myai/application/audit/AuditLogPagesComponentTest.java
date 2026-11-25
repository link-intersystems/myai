package com.linkintersystems.myai.application.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.port.in.audit.AuditSessionDetail;
import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import com.linkintersystems.myai.port.in.audit.PartView;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RouterCaller;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditLogPagesComponentTest {

    private static final AuthenticatedUser ADMIN = new AuthenticatedUser("admin", true);
    private static final AuthenticatedUser ALICE = new AuthenticatedUser("alice", false);

    private final AuditFixture fixture = new AuditFixture();
    private final ListAuditSessionsPortImplementor list = new ListAuditSessionsPortImplementor(fixture.repository,
            fixture.agents, fixture.clock());
    private final ViewAuditSessionPortImplementor view = new ViewAuditSessionPortImplementor(fixture.repository,
            fixture.agents);
    private final AdministerAuditLogPortImplementor admin = new AdministerAuditLogPortImplementor(fixture.settings,
            fixture.repository, fixture.adminLog, fixture.clock());

    @BeforeEach
    void recordSessions() throws IOException {
        RouteRequestPort router = fixture.auditedRouter("Hello");
        fixture.send(router, new RouterCaller(RouterCaller.Kind.USER, "alice"), Map.of("x-agent", "line", "x-session", "a"), "hi");
        fixture.advance(Duration.ofDays(10));
        fixture.send(router, RouterCaller.ANONYMOUS, Map.of(), "anonymous question");
    }

    @Test
    void adminsSeeAllSessionsAndUsersOnlyTheirOwn() {
        assertThat(list.sessions(ADMIN, AuditSessionFilter.NONE)).extracting(AuditSessionSummary::caller)
                .containsExactly("anonymous", "alice");
        assertThat(list.sessions(ALICE, AuditSessionFilter.NONE)).extracting(AuditSessionSummary::agent)
                .containsExactly("Line agent");
        assertThat(list.sessions(ALICE, AuditSessionFilter.NONE)).extracting(AuditSessionSummary::storedBytes)
                .containsExactly(7L);
        assertThat(list.sessions(new AuthenticatedUser("bob", false), AuditSessionFilter.NONE)).isEmpty();
    }

    @Test
    void filtersByUserAgentAndDay() {
        assertThat(list.sessions(ADMIN, filter(Optional.of("alice"), Optional.empty(), Optional.empty(), Optional.empty())))
                .hasSize(1);
        assertThat(list.sessions(ADMIN, filter(Optional.empty(), Optional.of("fallback-agent"), Optional.empty(), Optional.empty()))).extracting(AuditSessionSummary::caller).containsExactly("anonymous");
        assertThat(list.sessions(ADMIN, filter(Optional.empty(), Optional.empty(), Optional.of(LocalDate.parse("2026-12-01")), Optional.empty()))).extracting(AuditSessionSummary::caller).containsExactly("anonymous");
    }

    @Test
    void showsASessionAsConversationWithItsExactExchange() {
        String id = list.sessions(ALICE, AuditSessionFilter.NONE).getFirst().id();

        AuditSessionDetail detail = view.session(ALICE, id).orElseThrow();

        assertThat(detail.clientSessionId()).hasValue("a");
        assertThat(detail.threads()).singleElement().satisfies(thread -> {
            assertThat(thread.messages()).extracting(message -> message.role()).containsExactly("user", "assistant");
            assertThat(thread.messages().getLast().parts()).containsExactly(new PartView(PartView.Kind.TEXT, "", "Hello"));
            assertThat(thread.metadata()).containsEntry("lines", "2");
            assertThat(thread.requests()).singleElement().satisfies(request -> assertThat(request.model()).isEqualTo("qwen"));
            assertThat(thread.latest()).hasValueSatisfying(exchange -> assertThat(exchange.requestBody()).isEqualTo("hi"));
        });
        assertThat(view.session(new AuthenticatedUser("bob", false), id)).isEmpty();
        assertThat(view.session(ADMIN, "../etc")).isEmpty();
    }

    @Test
    void switchingOnAndOffIsRecordedAsAdminEntry() {
        admin.enable(false, ADMIN);
        admin.enable(false, ADMIN);
        admin.enable(true, ADMIN);

        assertThat(admin.adminEntries()).extracting(entry -> entry.action())
                .containsExactlyInAnyOrder("switched the audit log off", "switched the audit log on");
        assertThat(admin.enabled()).isTrue();
        assertThatThrownBy(() -> admin.enable(false, ALICE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void filtersBySessionsLastActiveMoreThanSomeDaysAgo() {
        assertThat(list.sessions(ADMIN, filter(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(5))))
                .extracting(AuditSessionSummary::caller).containsExactly("alice");
        assertThat(list.sessions(ADMIN, filter(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(11))))
                .isEmpty();
    }

    @Test
    void deletesExactlyTheFilteredSessionsAndRecordsIt() {
        assertThat(admin.delete(filter(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(5)), ADMIN))
                .isEqualTo(1);

        assertThat(list.sessions(ADMIN, AuditSessionFilter.NONE)).extracting(AuditSessionSummary::caller)
                .containsExactly("anonymous");
        assertThat(admin.adminEntries()).extracting(entry -> entry.action())
                .containsExactly("deleted 1 audit sessions last active more than 5 days ago");
    }

    @Test
    void exportsTheFilteredSessionsAndRecordsIt() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        admin.export(filter(Optional.of("alice"), Optional.empty(), Optional.empty(), Optional.empty()), ADMIN, out);

        assertThat(out.toString(StandardCharsets.UTF_8)).startsWith("line-agent-").doesNotContain("fallback-agent");
        assertThat(admin.adminEntries()).extracting(entry -> entry.action())
                .containsExactly("exported 1 audit sessions of user alice");
        assertThatThrownBy(() -> admin.export(AuditSessionFilter.NONE, ALICE, out)).isInstanceOf(IllegalArgumentException.class);
    }

    private AuditSessionFilter filter(Optional<String> user, Optional<String> agent, Optional<LocalDate> since,
            Optional<Integer> inactiveDays) {
        return new AuditSessionFilter(user, agent, since, inactiveDays);
    }
}
