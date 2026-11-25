package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.audit.AdministerAuditLogPort;
import com.linkintersystems.myai.port.in.audit.AuditDeletion;
import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.audit.ViewAuditSessionPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public final class AuditController {

    static final String PATH = "/audit";
    private static final String REDIRECT = "redirect:" + PATH;
    private static final int DEFAULT_DELETION_DAYS = 180;

    private final ListAuditSessionsPort sessions;
    private final ViewAuditSessionPort session;
    private final AdministerAuditLogPort administration;

    public AuditController(ListAuditSessionsPort sessions, ViewAuditSessionPort session, AdministerAuditLogPort administration) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.session = Objects.requireNonNull(session, "session");
        this.administration = Objects.requireNonNull(administration, "administration");
    }

    @GetMapping(PATH)
    public String page(@RequestParam Optional<String> user, @RequestParam Optional<String> agent,
            @RequestParam Optional<String> since, @RequestParam Optional<Integer> days, HttpServletRequest request,
            Model model) {
        AuthenticatedUser viewer = new SessionUser(request).current();
        AuditSessionFilter filter = new AuditSessionFilter(nonBlank(user), nonBlank(agent), nonBlank(since).flatMap(this::day));
        model.addAttribute("sessions", sessions.sessions(viewer, filter));
        model.addAttribute("user", user.orElse(""));
        model.addAttribute("agent", agent.orElse(""));
        model.addAttribute("since", since.orElse(""));
        model.addAttribute("enabled", administration.enabled());
        if (viewer.admin()) {
            int deletionDays = days.filter(value -> value >= 0).orElse(DEFAULT_DELETION_DAYS);
            model.addAttribute("days", deletionDays);
            model.addAttribute("deletion", administration.deletionOlderThan(deletionDays));
            model.addAttribute("adminEntries", administration.adminEntries());
        }
        return "audit";
    }

    @GetMapping(PATH + "/sessions/{id}")
    public String session(@PathVariable String id, HttpServletRequest request, Model model) {
        model.addAttribute("audit", session.session(new SessionUser(request).current(), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "audit-session";
    }

    @PostMapping(PATH + "/enabled")
    public String enable(@RequestParam boolean enabled, HttpServletRequest request, RedirectAttributes redirect) {
        administration.enable(enabled, new SessionUser(request).current());
        redirect.addFlashAttribute("notice", enabled ? "The audit log is on." : "The audit log is off.");
        return REDIRECT;
    }

    @PostMapping(PATH + "/deletion")
    public String delete(@RequestParam int days, HttpServletRequest request, RedirectAttributes redirect) {
        if (days < 0) {
            redirect.addFlashAttribute("error", "The number of days must not be negative.");
            return REDIRECT;
        }
        AuditDeletion deletion = administration.deleteOlderThan(days, new SessionUser(request).current());
        redirect.addFlashAttribute("notice", "Deleted " + deletion.sessions() + " audit sessions last active before "
                + deletion.cutoff() + ".");
        return REDIRECT;
    }

    private Optional<String> nonBlank(Optional<String> value) {
        return value.map(String::strip).filter(text -> !text.isEmpty());
    }

    private Optional<LocalDate> day(String value) {
        try {
            return Optional.of(LocalDate.parse(value));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
