package com.marketx.common.web;

public final class UserHeaders {
    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLES = "X-User-Roles";
    public static final String KYC_STATUS = "X-Kyc-Status";
    public static final String USER_NAME = "X-User-Name";
    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String INTERNAL_KEY = "X-Internal-Key";
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private UserHeaders() {}
}
