package com.linkintersystems.myai.adapter.web.certificate;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

public final class HttpsRedirect extends OncePerRequestFilter implements Ordered {

    private static final int DEFAULT_HTTPS_PORT = 443;

    private final int port;
    private final int httpsPort;

    public HttpsRedirect(int port, int httpsPort) {
        if (port <= 0 || httpsPort <= 0) {
            throw new IllegalArgumentException("The redirect port and the HTTPS port must be fixed ports: " + port + ", " + httpsPort);
        }
        this.port = port;
        this.httpsPort = httpsPort;
    }

    int port() {
        return port;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getLocalPort() == port) {
            response.setStatus(HttpServletResponse.SC_MOVED_PERMANENTLY);
            response.setHeader("Location", httpsUrlOf(request));
        } else {
            chain.doFilter(request, response);
        }
    }

    private String httpsUrlOf(HttpServletRequest request) {
        String portSuffix = httpsPort == DEFAULT_HTTPS_PORT ? "" : ":" + httpsPort;
        String query = request.getQueryString() == null ? "" : "?" + request.getQueryString();
        return "https://" + request.getServerName() + portSuffix + request.getRequestURI() + query;
    }
}
