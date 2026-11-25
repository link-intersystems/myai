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
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditLogPagesComponentTest {

    private static final AuthenticatedUser ADMIN = new AuthenticatedUser("admin", true);
    private static final AuthenticatedUser ALICE = new AuthenticatedUser("alice", false);

    private final AuditFixture fixture = new AuditFixture();
    private final ListAuditSessionsPortImplementor list = new ListAuditSessionsPortImplementor(fixture.repository,
            fixture.agents, ZoneOffset.UTC);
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
        assertThat(list.sessions(new AuthenticatedUser("bob", false), AuditSessionFilter.NONE)).isEmpty();
    }

    @Test
    void filtersByUserAgentAndDay() {
        assertThat(list.sessions(ADMIN, new AuditSessionFilter(Optional.of("alice"), Optional.empty(), Optional.empty())))
                .hasSize(1);
        assertThat(list.sessions(ADMIN, new AuditSessionFilter(Optional.empty(), Optional.of("fallback-agent"),
                Optional.empty()))).extracting(AuditSessionSummary::caller).containsExactly("anonymous");
        assertThat(list.sessions(ADMIN, new AuditSessionFilter(Optional.empty(), Optional.empty(),
                Optional.of(LocalDate.parse("2026-12-01"))))).extracting(AuditSessionSummary::caller).containsExactly("anonymous");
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
    void deletesSessionsLastActiveBeforeTheCutoffAndRecordsIt() {
        assertThat(admin.deletionOlderThan(5).sessions()).isEqualTo(1);

        assertThat(admin.deleteOlderThan(5, ADMIN).sessions()).isEqualTo(1);

        assertThat(list.sessions(ADMIN, AuditSessionFilter.NONE)).extracting(AuditSessionSummary::caller)
                .containsExactly("anonymous");
        assertThat(admin.adminEntries()).extracting(entry -> entry.action()).singleElement()
                .satisfies(action -> assertThat(action).startsWith("deleted 1 audit sessions last active before"));
        assertThat(admin.deletionOlderThan(0).sessions()).isZero();
    }
}
