package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.ForwardWebInterfacePort;
import com.linkintersystems.myai.port.in.service.WebInterfaceRequest;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

public final class WebInterfaceFallbackFilter extends OncePerRequestFilter implements Ordered {

    static final int ORDER = AuthenticationFilter.ORDER + 10;
    private static final List<String> MYAI_PATHS = List.of("/services", "/devices", "/dashboard", "/users", SecretsController.PATH, "/account", "/login",
            "/logout", "/register", "/routing", RouterController.PREFIX, "/myai", "/myai-assets", "/plugins", "/error");

    private final ForwardWebInterfacePort webInterfaces;

    public WebInterfaceFallbackFilter(ForwardWebInterfacePort webInterfaces) {
        this.webInterfaces = Objects.requireNonNull(webInterfaces, "webInterfaces");
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<String> service = new WebInterfaceCookie(request).serviceId();
        String path = request.getRequestURI();
        if (service.isEmpty() || !request.getContextPath().isEmpty() || isMyaiPath(path)
                || request.getAttribute(SessionUser.REQUEST_ATTRIBUTE) == null) {
            chain.doFilter(request, response);
            return;
        }
        String query = request.getQueryString();
        webInterfaces.forward(new WebInterfaceRequest(service.get(), request.getMethod(), path + (query == null ? "" : "?" + query),
                headersOf(request), request.getInputStream().readAllBytes()), (status, headers) -> {
                    response.setStatus(status);
                    headers.forEach(response::setHeader);
                    return response.getOutputStream();
                });
    }

    private boolean isMyaiPath(String path) {
        return MYAI_PATHS.stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    private Map<String, String> headersOf(HttpServletRequest request) {
        Map<String, String> headers = new LinkedHashMap<>();
        Collections.list(request.getHeaderNames()).forEach(name -> headers.put(name, request.getHeader(name)));
        return headers;
    }
}
