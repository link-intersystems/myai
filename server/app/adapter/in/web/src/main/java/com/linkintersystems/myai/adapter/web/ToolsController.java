package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.backup.BackupDisabledException;
import com.linkintersystems.myai.port.in.backup.BackupPort;
import com.linkintersystems.myai.port.in.backup.BackupRejectedException;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;

@Controller
public final class ToolsController {

    static final String PATH = "/tools";

    private final BackupPort backup;
    private final Clock clock;

    public ToolsController(BackupPort backup, Clock clock) {
        this.backup = Objects.requireNonNull(backup, "backup");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @GetMapping(PATH)
    public String page(Model model) {
        model.addAttribute("backupEnabled", backup.enabled());
        return "tools";
    }

    @PostMapping(PATH + "/backup")
    public String enableBackup(@RequestParam(defaultValue = "false") boolean enabled) {
        backup.enable(enabled);
        return "redirect:" + PATH;
    }

    @PostMapping(PATH + "/backup/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "false") boolean secrets) {
        String fileName = "myai-backup-" + LocalDate.now(clock) + (secrets ? "-with-secrets" : "") + ".json";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .body(backup.export(secrets).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(PATH + "/backup/import")
    public String restore(@RequestParam("file") MultipartFile file, HttpServletRequest request, Model model) throws IOException {
        try {
            model.addAttribute("restored", backup.restore(new String(file.getBytes(), StandardCharsets.UTF_8),
                    new SessionUser(request).current()));
        } catch (BackupRejectedException | SwitchInProgressException e) {
            model.addAttribute("error", e.getMessage());
        }
        return page(model);
    }

    @ExceptionHandler(BackupDisabledException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String disabled(BackupDisabledException e, Model model) {
        model.addAttribute("error", e.getMessage());
        return page(model);
    }
}
