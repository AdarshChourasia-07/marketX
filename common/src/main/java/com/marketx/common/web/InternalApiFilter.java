package com.marketx.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Protects /internal/** endpoints: only callers that know the shared internal key
 * (other MarketX services) may use them. The gateway never routes /internal/**.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class InternalApiFilter extends OncePerRequestFilter {

    private final String internalKey;

    public InternalApiFilter(@Value("${marketx.internal-key}") String internalKey) {
        this.internalKey = internalKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/internal/")
                && !internalKey.equals(request.getHeader(UserHeaders.INTERNAL_KEY))) {
            response.setStatus(403);
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":403,\"code\":\"FORBIDDEN\",\"message\":\"Internal endpoint\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
