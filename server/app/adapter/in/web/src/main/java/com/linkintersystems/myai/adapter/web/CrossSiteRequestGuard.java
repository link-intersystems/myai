package com.linkintersystems.myai.adapter.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

public final class CrossSiteRequestGuard extends OncePerRequestFilter implements Ordered {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private static final Set<String> SAME_SITE_FETCHES = Set.of("same-origin", "none");

    @Override
    public int getOrder() {
        return AuthenticationFilter.ORDER - 10;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SAFE_METHODS.contains(request.getMethod()) || isSameSite(request)) {
            chain.doFilter(request, response);
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Cross-site requests are not allowed");
        }
    }

    private boolean isSameSite(HttpServletRequest request) {
        Optional<String> fetchSite = Optional.ofNullable(request.getHeader("Sec-Fetch-Site"));
        if (fetchSite.isPresent()) {
            return SAME_SITE_FETCHES.contains(fetchSite.get());
        }
        return Optional.ofNullable(request.getHeader("Origin"))
                .map(origin -> hostOf(origin).equalsIgnoreCase(String.valueOf(request.getHeader("Host"))))
                .orElse(true);
    }

    private String hostOf(String origin) {
        URI uri = URI.create(origin);
        return uri.getPort() < 0 ? String.valueOf(uri.getHost()) : uri.getHost() + ":" + uri.getPort();
    }
}
