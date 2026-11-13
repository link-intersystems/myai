package com.linkintersystems.myai.adapter.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public final class ShellController {

    @GetMapping("/")
    public String shell() {
        return "shell";
    }
}
