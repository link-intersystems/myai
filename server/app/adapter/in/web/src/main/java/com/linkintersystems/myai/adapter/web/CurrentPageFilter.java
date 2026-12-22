package com.linkintersystems.myai.adapter.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

public final class CurrentPageFilter extends OncePerRequestFilter {

    static final String REQUEST_ATTRIBUTE = "currentPage";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        request.setAttribute(REQUEST_ATTRIBUTE, firstSegmentOf(request.getRequestURI().substring(request.getContextPath().length())));
        chain.doFilter(request, response);
    }

    private String firstSegmentOf(String path) {
        String withoutSlash = path.startsWith("/") ? path.substring(1) : path;
        int end = withoutSlash.indexOf('/');
        return end < 0 ? withoutSlash : withoutSlash.substring(0, end);
    }
}
