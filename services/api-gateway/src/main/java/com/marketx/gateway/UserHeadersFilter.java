package com.marketx.gateway;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Runs after Spring Security. Removes any identity headers the client tried to send,
 * then adds trusted X-User-* headers taken from the validated JWT. Services rely on these.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class UserHeadersFilter extends OncePerRequestFilter {

    private static final Set<String> STRIPPED = Set.of(
            "x-user-id", "x-user-roles", "x-kyc-status", "x-user-name", "x-internal-key");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Enumeration<String> names = request.getHeaderNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (STRIPPED.contains(name.toLowerCase())) continue;
            headers.put(name, Collections.list(request.getHeaders(name)));
        }

        String correlationId = request.getHeader("X-Correlation-Id");
        if (correlationId == null || correlationId.isBlank()) correlationId = UUID.randomUUID().toString();
        headers.put("X-Correlation-Id", List.of(correlationId));
        response.setHeader("X-Correlation-Id", correlationId);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            Jwt jwt = token.getToken();
            List<String> roles = jwt.getClaimAsStringList("roles");
            headers.put("X-User-Id", List.of(jwt.getSubject()));
            headers.put("X-User-Roles", List.of(roles == null ? "" : String.join(",", roles)));
            String kyc = jwt.getClaimAsString("kyc");
            headers.put("X-Kyc-Status", List.of(kyc == null ? "PENDING" : kyc));
            String name = jwt.getClaimAsString("name");
            if (name != null) headers.put("X-User-Name", List.of(URLEncoder.encode(name, StandardCharsets.UTF_8)));
        }

        chain.doFilter(new HeaderOverrideRequest(request, headers), response);
    }

    private static final class HeaderOverrideRequest extends HttpServletRequestWrapper {
        private final Map<String, List<String>> headers;

        HeaderOverrideRequest(HttpServletRequest request, Map<String, List<String>> headers) {
            super(request);
            this.headers = headers;
        }

        @Override
        public String getHeader(String name) {
            List<String> values = headers.get(name);
            return values == null || values.isEmpty() ? null : values.get(0);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            List<String> values = headers.get(name);
            return Collections.enumeration(values == null ? List.of() : values);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            return Collections.enumeration(new ArrayList<>(headers.keySet()));
        }
    }
}
