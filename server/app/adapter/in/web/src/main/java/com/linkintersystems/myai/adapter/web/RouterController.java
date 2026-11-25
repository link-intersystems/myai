package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public final class RouterController {

    static final String PREFIX = "/router";

    private final RouteRequestPort router;

    public RouterController(RouteRequestPort router) {
        this.router = Objects.requireNonNull(router, "router");
    }

    @RequestMapping(PREFIX + "/**")
    public void route(HttpServletRequest request, HttpServletResponse response) throws IOException {
        router.route(new RouterRequest(request.getMethod(), pathOf(request), headersOf(request),
                request.getInputStream().readAllBytes(), new RouterCallerAttribute(request).get()), (status, headers) -> {
                    response.setStatus(status);
                    headers.forEach(response::setHeader);
                    return response.getOutputStream();
                });
    }

    private String pathOf(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length() + PREFIX.length());
        String query = request.getQueryString();
        return (path.isEmpty() ? "/" : path) + (query == null ? "" : "?" + query);
    }

    private Map<String, String> headersOf(HttpServletRequest request) {
        Map<String, String> headers = new LinkedHashMap<>();
        Collections.list(request.getHeaderNames()).forEach(name -> headers.put(name, request.getHeader(name)));
        return headers;
    }
}
