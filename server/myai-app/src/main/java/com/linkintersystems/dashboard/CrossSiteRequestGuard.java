package com.linkintersystems.dashboard;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.util.Set;

/**
 * Rejects state-changing requests without an {@code X-Requested-With} header. A page on another site
 * can only send that header after a CORS preflight, which this app never allows, so it cannot make a
 * visitor's browser pull or delete models or change the router configuration.
 */
@Configuration
public class CrossSiteRequestGuard implements WebMvcConfigurer, HandlerInterceptor {
    public static final String HEADER = "X-Requested-With";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (SAFE_METHODS.contains(request.getMethod()) || request.getHeader(HEADER) != null) {
            return true;
        }
        response.sendError(HttpServletResponse.SC_FORBIDDEN, HEADER + " header required");
        return false;
    }
}
