package com.marketx.auth.web;

import com.marketx.auth.service.AccountService;
import com.marketx.auth.service.KeyService;
import com.marketx.auth.service.TokenService;
import com.marketx.auth.web.Dtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String COOKIE = "mx_rt";
    static final String COOKIE_PATH = "/api/v1/auth";

    private final AccountService accounts;
    private final TokenService tokens;
    private final KeyService keys;
    private final boolean secureCookie;

    public AuthController(AccountService accounts, TokenService tokens, KeyService keys,
                          @Value("${marketx.cookie-secure:false}") boolean secureCookie) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.keys = keys;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto signup(@Valid @RequestBody SignupRequest request) {
        return accounts.signup(request);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        AccountService.Session session = accounts.login(request, clientIp(http));
        return withCookie(session);
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@CookieValue(name = COOKIE, required = false) String refreshToken) {
        return withCookie(accounts.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String refreshToken) {
        tokens.revoke(refreshToken);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString()).build();
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return keys.jwks();
    }

    private ResponseEntity<TokenResponse> withCookie(AccountService.Session session) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), TokenService.REFRESH_TTL).toString())
                .body(session.response());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path(COOKIE_PATH).maxAge(maxAge).build();
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return request.getRemoteAddr();
    }
}
