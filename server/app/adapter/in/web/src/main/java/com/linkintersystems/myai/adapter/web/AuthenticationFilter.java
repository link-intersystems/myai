package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.user.AuthenticateUserPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.in.user.RecalledLogin;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import java.util.Objects;
import java.util.Optional;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

public final class AuthenticationFilter extends OncePerRequestFilter implements Ordered {

    static final int ORDER = Ordered.LOWEST_PRECEDENCE - 100;

    static final String LOGIN_EXPIRES = "loginExpiresAt";
    private static final String LOGIN_EXPIRES_HEADER = "X-Myai-Login-Expires";
    private static final List<String> PUBLIC_PATHS = List.of("/login", "/register", "/error");
    private static final List<String> PUBLIC_PREFIXES = List.of("/myai-assets/", RouterController.PREFIX + "/");
    private static final List<String> ADMIN_PREFIXES = List.of("/users", ImageUpdatesController.PATH, SecretsController.PATH, ToolsController.PATH,
            ProfilesController.WARNINGS_PATH, AuditController.EXPORT_PATH);
    private static final List<String> ADMIN_CHANGE_PREFIXES = List.of(ProfilesController.PATH, AuditController.PATH,
            RoutingPageController.THROUGHPUT_PATH);
    private static final List<String> USER_CHANGE_PREFIXES = List.of(ProfileSwitchController.PATH);
    private static final Pattern ADMIN_PATHS = Pattern.compile("/services/[^/]+/files(/.*)?");

    private final AuthenticateUserPort authentication;
    private final RememberMePort rememberMe;

    public AuthenticationFilter(AuthenticateUserPort authentication, RememberMePort rememberMe) {
        this.authentication = Objects.requireNonNull(authentication, "authentication");
        this.rememberMe = Objects.requireNonNull(rememberMe, "rememberMe");
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = pathWithinApplication(request);
        Optional<RecalledLogin> remembered = isStatic(path) ? Optional.empty() : remembered(request, response);
        SessionUser sessionUser = new SessionUser(request);
        Optional<AuthenticatedUser> session = sessionUser.name().flatMap(authentication::current);
        if (session.isEmpty()) {
            remembered.ifPresent(found -> sessionUser.logIn(found.user()));
        }
        Optional<AuthenticatedUser> user = session.or(() -> remembered.map(RecalledLogin::user))
                .or(() -> apiTokenUser(request, path));
        user.ifPresent(found -> {
            request.setAttribute(SessionUser.REQUEST_ATTRIBUTE, found);
            if (!isStatic(path)) {
                long expires = remembered.map(RecalledLogin::expiresAt).or(sessionUser::expiresAt)
                        .map(Instant::toEpochMilli).orElse(0L);
                request.setAttribute(LOGIN_EXPIRES, expires);
                response.setHeader(LOGIN_EXPIRES_HEADER, String.valueOf(expires));
            }
        });
        if (isPublic(path)) {
            chain.doFilter(request, response);
        } else if (user.isEmpty()) {
            unauthenticated(request, response);
        } else if ((isAdminOnly(path) || isAdminOnlyChange(request.getMethod(), path)) && !user.get().admin()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Only an admin may do this");
        } else {
            chain.doFilter(request, response);
        }
    }

    private String pathWithinApplication(HttpServletRequest request) {
        return request.getServletPath() + Objects.requireNonNullElse(request.getPathInfo(), "");
    }

    private Optional<RecalledLogin> remembered(HttpServletRequest request, HttpServletResponse response) {
        RememberMeCookie cookie = new RememberMeCookie(request, response);
        List<String> tokens = cookie.tokens();
        if (tokens.isEmpty()) {
            return Optional.empty();
        }
        for (String token : tokens) {
            Optional<RecalledLogin> login = rememberMe.recall(token);
            if (login.isPresent()) {
                cookie.set(token, Duration.between(Instant.now(), login.get().expiresAt()));
                return login;
            }
        }
        cookie.clear();
        return Optional.empty();
    }

    private void unauthenticated(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (request.getMethod().equals("GET")) {
            response.sendRedirect(request.getContextPath() + "/login");
        } else {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Log in first");
        }
    }

    private Optional<AuthenticatedUser> apiTokenUser(HttpServletRequest request, String path) {
        if (!new WebInterfacePath(path).isWebInterface()) {
            return Optional.empty();
        }
        return new ApiTokenHeader(request).token().flatMap(authentication::byApiToken);
    }

    private boolean isPublic(String path) {
        return PUBLIC_PATHS.contains(path) || isStatic(path);
    }

    private boolean isStatic(String path) {
        return PUBLIC_PREFIXES.stream().anyMatch(path::startsWith) || path.equals(RouterController.PREFIX);
    }

    private boolean isAdminOnlyChange(String method, String path) {
        return !method.equals("GET") && isBelowAny(ADMIN_CHANGE_PREFIXES, path) && !isBelowAny(USER_CHANGE_PREFIXES, path);
    }

    private boolean isBelowAny(List<String> prefixes, String path) {
        return prefixes.stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    private boolean isAdminOnly(String path) {
        return ADMIN_PREFIXES.stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"))
                || ADMIN_PATHS.matcher(path).matches();
    }
}
