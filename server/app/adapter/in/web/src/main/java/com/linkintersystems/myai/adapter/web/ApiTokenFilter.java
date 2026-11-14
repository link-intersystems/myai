package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.AuthenticateServicePort;
import com.linkintersystems.myai.port.in.user.AuthenticateUserPort;
import com.linkintersystems.myai.port.in.user.RouterAccessPort;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import org.springframework.web.filter.OncePerRequestFilter;

public final class ApiTokenFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";
    private static final String UNAUTHORIZED = """
            {"type":"error","error":{"type":"authentication_error","message":"Send your myai API token as Bearer token or x-api-key"}}""";

    private final AuthenticateUserPort authentication;
    private final RouterAccessPort access;
    private final AuthenticateServicePort services;

    public ApiTokenFilter(AuthenticateUserPort authentication, RouterAccessPort access, AuthenticateServicePort services) {
        this.authentication = Objects.requireNonNull(authentication, "authentication");
        this.access = Objects.requireNonNull(access, "access");
        this.services = Objects.requireNonNull(services, "services");
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !(path.equals(RouterController.PREFIX) || path.startsWith(RouterController.PREFIX + "/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<String> token = token(request);
        if (access.anonymousAllowed() || token.flatMap(authentication::byApiToken).isPresent()
                || token.filter(services::accepts).isPresent()) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getOutputStream().write(UNAUTHORIZED.getBytes(StandardCharsets.UTF_8));
    }

    private Optional<String> token(HttpServletRequest request) {
        Optional<String> bearer = Optional.ofNullable(request.getHeader("Authorization"))
                .filter(header -> header.regionMatches(true, 0, BEARER, 0, BEARER.length()))
                .map(header -> header.substring(BEARER.length()).strip());
        return bearer.or(() -> Optional.ofNullable(request.getHeader("x-api-key")).map(String::strip))
                .filter(token -> !token.isEmpty());
    }
}
