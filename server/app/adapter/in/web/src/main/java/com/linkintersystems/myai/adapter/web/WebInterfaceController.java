package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.ForwardWebInterfacePort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import com.linkintersystems.myai.port.in.service.WebInterfaceRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public final class WebInterfaceController {

    private static final String DIRECT = "/direct";

    private final ForwardWebInterfacePort webInterfaces;
    private final WebInterfaceFramingPort framing;
    private final ListLlmServicesPort services;

    public WebInterfaceController(ForwardWebInterfacePort webInterfaces, WebInterfaceFramingPort framing,
            ListLlmServicesPort services) {
        this.webInterfaces = Objects.requireNonNull(webInterfaces, "webInterfaces");
        this.framing = Objects.requireNonNull(framing, "framing");
        this.services = Objects.requireNonNull(services, "services");
    }

    @GetMapping("/services/{id}/web")
    public void root(HttpServletResponse response) {
        redirect(response, "web/");
    }

    @GetMapping("/services/{id}/web/")
    public String frame(@PathVariable String id, Model model, HttpServletResponse response) {
        if (!framing.framed()) {
            redirect(response, "direct/");
            return null;
        }
        model.addAttribute("serviceId", id);
        model.addAttribute("serviceName", services.services().stream().filter(service -> service.id().value().equals(id))
                .map(service -> service.name().value()).findFirst().orElse(id));
        return "web-interface";
    }

    @GetMapping("/services/{id}/web/direct")
    public void directRoot(HttpServletResponse response) {
        redirect(response, "direct/");
    }

    @GetMapping("/services/{id}/web/direct/**")
    public void openAtTheRoot(@PathVariable String id, HttpServletRequest request, HttpServletResponse response) {
        new WebInterfaceCookie(request).set(response, id);
        redirect(response, pathOf(request, id));
    }

    @RequestMapping("/services/{id}/web/direct/**")
    public void forward(@PathVariable String id, HttpServletRequest request, HttpServletResponse response) throws IOException {
        webInterfaces.forward(new WebInterfaceRequest(id, request.getMethod(), pathOf(request, id), headersOf(request),
                request.getInputStream().readAllBytes()), (status, headers) -> {
                    response.setStatus(status);
                    headers.forEach(response::setHeader);
                    return response.getOutputStream();
                });
    }

    private String pathOf(HttpServletRequest request, String id) {
        String prefix = request.getContextPath() + "/services/" + id + "/web" + DIRECT;
        String query = request.getQueryString();
        return request.getRequestURI().substring(prefix.length()) + (query == null ? "" : "?" + query);
    }

    private void redirect(HttpServletResponse response, String location) {
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", location);
    }

    private Map<String, String> headersOf(HttpServletRequest request) {
        Map<String, String> headers = new LinkedHashMap<>();
        Collections.list(request.getHeaderNames()).forEach(name -> headers.put(name, request.getHeader(name)));
        return headers;
    }
}
