package com.marketx.common.web;

import com.marketx.common.error.ApiException;

import java.util.Set;

/**
 * The caller, as identified by the API gateway after it validated the JWT.
 * Built from the trusted X-User-* headers; services never read identity from the request body.
 */
public record AuthUser(Long id, Set<String> roles, String kycStatus, String name) {

    public boolean isAdmin() { return roles.contains("ADMIN"); }

    public void requireAdmin() {
        if (!isAdmin()) throw ApiException.forbidden("FORBIDDEN", "Admin access required");
    }

    public void requireInvestor() {
        if (!roles.contains("INVESTOR")) throw ApiException.forbidden("FORBIDDEN", "Investor access required");
    }

    public void requireKycVerified() {
        if (!"VERIFIED".equals(kycStatus)) {
            throw ApiException.forbidden("KYC_REQUIRED", "Complete KYC verification first");
        }
    }
}
