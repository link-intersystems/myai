package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.audit.AdministerAuditLogPort;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.audit.ViewAuditSessionPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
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
import org.springframework.web.util.UriComponentsBuilder;

@Controller
public final class AuditController {

    static final String PATH = "/audit";
    static final String EXPORT_PATH = PATH + "/export";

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
            @RequestParam Optional<String> since, @RequestParam Optional<String> days, HttpServletRequest request,
            Model model) {
        AuthenticatedUser viewer = new SessionUser(request).current();
        AuditFilterParameters parameters = new AuditFilterParameters(user, agent, since, days);
        List<AuditSessionSummary> shown = sessions.sessions(viewer, parameters.filter());
        model.addAttribute("sessions", shown.stream().map(AuditSessionRow::new).toList());
        model.addAttribute("shownSize", new FileSize(shown.stream().mapToLong(AuditSessionSummary::storedBytes).sum()).text());
        model.addAllAttributes(parameters.values());
        model.addAttribute("filtered", parameters.filter().description());
        model.addAttribute("enabled", administration.enabled());
        if (viewer.admin()) {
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
        return "redirect:" + PATH;
    }

    @PostMapping(PATH + "/deletion")
    public String delete(@RequestParam Optional<String> user, @RequestParam Optional<String> agent,
            @RequestParam Optional<String> since, @RequestParam Optional<String> days, HttpServletRequest request,
            RedirectAttributes redirect) {
        AuditFilterParameters parameters = new AuditFilterParameters(user, agent, since, days);
        int deleted = administration.delete(parameters.filter(), new SessionUser(request).current());
        redirect.addFlashAttribute("notice", "Deleted " + deleted + " audit sessions.");
        return "redirect:" + withFilter(PATH, parameters);
    }

    @GetMapping(EXPORT_PATH)
    public void export(@RequestParam Optional<String> user, @RequestParam Optional<String> agent,
            @RequestParam Optional<String> since, @RequestParam Optional<String> days, HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        AuditFilterParameters parameters = new AuditFilterParameters(user, agent, since, days);
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename=\"audit-log-" + LocalDate.now() + ".zip\"");
        administration.export(parameters.filter(), new SessionUser(request).current(), response.getOutputStream());
    }

    private String withFilter(String path, AuditFilterParameters parameters) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath(path);
        parameters.values().forEach((name, value) -> {
            if (!value.isBlank()) {
                uri.queryParam(name, value);
            }
        });
        return uri.encode().toUriString();
    }
}
