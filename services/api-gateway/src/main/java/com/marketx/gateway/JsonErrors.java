package com.marketx.gateway;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

import java.io.IOException;
import java.time.Instant;

/** Writes 401/403 in the same JSON shape the services use. */
final class JsonErrors {

    private JsonErrors() {}

    static void unauthenticated(HttpServletRequest req, HttpServletResponse res, AuthenticationException ex) throws IOException {
        write(res, 401, "UNAUTHENTICATED", "Login required or session expired", req.getRequestURI());
    }

    static void forbidden(HttpServletRequest req, HttpServletResponse res, AccessDeniedException ex) throws IOException {
        write(res, 403, "FORBIDDEN", "You do not have access to this resource", req.getRequestURI());
    }

    private static void write(HttpServletResponse res, int status, String code, String message, String path) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status
                + ",\"code\":\"" + code + "\",\"message\":\"" + message + "\",\"path\":\"" + path + "\",\"fieldErrors\":[]}");
    }
}
