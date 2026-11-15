package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.ForwardWebInterfacePort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.in.service.WebInterfaceRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public final class WebInterfaceController {

    private static final String EMBED = "embed";

    private final ForwardWebInterfacePort webInterfaces;
    private final ListLlmServicesPort services;

    public WebInterfaceController(ForwardWebInterfacePort webInterfaces, ListLlmServicesPort services) {
        this.webInterfaces = Objects.requireNonNull(webInterfaces, "webInterfaces");
        this.services = Objects.requireNonNull(services, "services");
    }

    @GetMapping("/services/{id}/{name}")
    public void root(@PathVariable String name, HttpServletRequest request, HttpServletResponse response) {
        String query = request.getQueryString();
        redirect(response, name + "/" + (query == null ? "" : "?" + query));
    }

    @RequestMapping("/services/{id}/{name}/**")
    public String serve(@PathVariable String id, @PathVariable String name, HttpServletRequest request, HttpServletResponse response,
            Model model) throws IOException {
        EmbedRequest embed = new EmbedRequest(request);
        if (embed.isEmbedded()) {
            return framePage(id, name, embed, model);
        }
        forward(id, name, request, response);
        return null;
    }

    private String framePage(String id, String name, EmbedRequest embed, Model model) {
        Optional<LlmServiceSummary> service = serviceAt(id);
        model.addAttribute("serviceId", service.map(found -> found.id().value()).orElse(id));
        model.addAttribute("serviceName", service.map(found -> found.name().value()).orElse(id));
        model.addAttribute("webInterfaceTitle", service.stream().flatMap(found -> found.webInterfaces().stream())
                .filter(link -> link.name().equals(name)).map(link -> link.title()).findFirst().orElse(name));
        model.addAttribute("frameSource", embed.withoutEmbed());
        return "web-interface";
    }

    private Optional<LlmServiceSummary> serviceAt(String urlSegment) {
        return services.services().stream().filter(service -> service.id().value().equals(urlSegment)
                        || service.urlSegment().equals(urlSegment))
                .min(Comparator.comparing(service -> !service.status().isRunning()));
    }

    private void forward(String id, String name, HttpServletRequest request, HttpServletResponse response) throws IOException {
        webInterfaces.forward(new WebInterfaceRequest(id, name, request.getMethod(), pathOf(request, id, name), headersOf(request),
                request.getInputStream().readAllBytes()), (status, headers) -> {
                    response.setStatus(status);
                    headers.forEach(response::setHeader);
                    return response.getOutputStream();
                });
    }

    private String pathOf(HttpServletRequest request, String id, String name) {
        String prefix = request.getContextPath() + "/services/" + id + "/" + name;
        String query = request.getQueryString();
        return request.getRequestURI().substring(prefix.length()) + (query == null ? "" : "?" + query);
    }

    private void redirect(HttpServletResponse response, String location) {
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", location);
    }

    private Map<String, String> headersOf(HttpServletRequest request) {
        Map<String, String> headers = new LinkedHashMap<>();
        Collections.list(request.getHeaderNames()).forEach(header -> headers.put(header, request.getHeader(header)));
        return headers;
    }

    private record EmbedRequest(HttpServletRequest request) {

        boolean isEmbedded() {
            return request.getMethod().equals("GET") && "true".equals(request.getParameter(EMBED));
        }

        String withoutEmbed() {
            String query = request.getQueryString();
            String remaining = query == null ? "" : String.join("&", Arrays.stream(query.split("&"))
                    .filter(parameter -> !parameter.equals(EMBED) && !parameter.startsWith(EMBED + "=")).toList());
            return request.getRequestURI() + (remaining.isEmpty() ? "" : "?" + remaining);
        }
    }
}
