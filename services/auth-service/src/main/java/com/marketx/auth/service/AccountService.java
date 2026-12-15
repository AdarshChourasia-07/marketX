package com.marketx.auth.service;

import com.marketx.auth.domain.KycDetails;
import com.marketx.auth.domain.LoginAttempt;
import com.marketx.auth.domain.RefreshToken;
import com.marketx.auth.domain.User;
import com.marketx.auth.repo.KycRepository;
import com.marketx.auth.repo.LoginAttemptRepository;
import com.marketx.auth.repo.UserRepository;
import com.marketx.auth.web.Dtos.*;
import com.marketx.common.error.ApiException;
import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import com.marketx.common.web.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AccountService {

    public static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder(12);
    private static final int MAX_FAILED = 5;
    private static final Duration LOCK_WINDOW = Duration.ofMinutes(15);

    private final UserRepository users;
    private final KycRepository kycRepo;
    private final LoginAttemptRepository attempts;
    private final TokenService tokens;
    private final OutboxPublisher outbox;

    public AccountService(UserRepository users, KycRepository kycRepo, LoginAttemptRepository attempts,
                          TokenService tokens, OutboxPublisher outbox) {
        this.users = users;
        this.kycRepo = kycRepo;
        this.attempts = attempts;
        this.tokens = tokens;
        this.outbox = outbox;
    }

    /** Result of login/refresh: the body for the client plus the raw refresh token for the cookie. */
    public record Session(TokenResponse response, String refreshToken) {}

    @Transactional
    public UserDto signup(SignupRequest req) {
        String email = req.email().trim().toLowerCase();
        if (Period.between(req.dateOfBirth(), LocalDate.now()).getYears() < 18) {
            throw ApiException.badRequest("VALIDATION_FAILED", "You must be at least 18 years old");
        }
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists");
        if (users.existsByMobile(req.mobile())) throw ApiException.conflict("MOBILE_TAKEN", "This mobile number is already registered");

        User user = createUser(req.fullName().trim(), email, req.mobile(), req.dateOfBirth(), req.password(), "INVESTOR");
        KycDetails kyc = new KycDetails();
        kyc.setUserId(user.getId());
        kycRepo.save(kyc);

        outbox.publish(Topics.USER_REGISTERED, user.getId().toString(), "user.registered",
                Map.of("userId", user.getId(), "fullName", user.getFullName(), "email", user.getEmail(), "demo", false));
        return toDto(user, kyc);
    }

    User createUser(String name, String email, String mobile, LocalDate dob, String rawPassword, String role) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setMobile(mobile);
        user.setDateOfBirth(dob);
        user.setPasswordHash(ENCODER.encode(rawPassword));
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return users.save(user);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session login(LoginRequest req, String ip) {
        String email = req.email().trim().toLowerCase();
        long failed = attempts.countByEmailIgnoreCaseAndSuccessFalseAndAttemptedAtAfter(email, Instant.now().minus(LOCK_WINDOW));
        if (failed >= MAX_FAILED) {
            throw new ApiException(org.springframework.http.HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Too many failed attempts. Try again in 15 minutes.");
        }
        User user = users.findByEmailIgnoreCase(email).orElse(null);
        boolean ok = user != null && ENCODER.matches(req.password(), user.getPasswordHash());
        recordAttempt(email, ip, ok);
        if (!ok) throw ApiException.unauthorized("INVALID_CREDENTIALS", "Email or password is incorrect");
        if ("LOCKED".equals(user.getStatus())) {
            throw new ApiException(org.springframework.http.HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Your account is locked. Contact support.");
        }
        return issue(user, null);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String rawRefresh) {
        RefreshToken old = tokens.consume(rawRefresh);
        User user = users.findById(old.getUserId())
                .orElseThrow(() -> ApiException.unauthorized("REFRESH_TOKEN_INVALID", "Session expired"));
        if ("LOCKED".equals(user.getStatus())) {
            throw new ApiException(org.springframework.http.HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Your account is locked.");
        }
        return issue(user, old.getFamilyId());
    }

    private Session issue(User user, String familyId) {
        KycDetails kyc = kycOf(user.getId());
        String access = tokens.accessToken(user, kyc.getStatus());
        String refresh = tokens.newRefreshToken(user.getId(), familyId);
        TokenResponse body = new TokenResponse(access, "Bearer", TokenService.ACCESS_TTL.toSeconds(), toDto(user, kyc));
        return new Session(body, refresh);
    }

    private void recordAttempt(String email, String ip, boolean success) {
        LoginAttempt attempt = new LoginAttempt();
        attempt.setEmail(email);
        attempt.setIpAddress(ip == null ? "unknown" : ip.length() > 45 ? ip.substring(0, 45) : ip);
        attempt.setSuccess(success);
        attempt.setAttemptedAt(Instant.now());
        attempts.save(attempt);
    }

    @Transactional(readOnly = true)
    public UserDto me(Long userId) {
        User user = find(userId);
        return toDto(user, kycOf(userId));
    }

    @Transactional
    public UserDto updateProfile(Long userId, UpdateProfileRequest req) {
        User user = find(userId);
        if (users.existsByMobileAndIdNot(req.mobile(), userId)) {
            throw ApiException.conflict("MOBILE_TAKEN", "This mobile number is already registered");
        }
        user.setFullName(req.fullName().trim());
        user.setMobile(req.mobile());
        user.setUpdatedAt(Instant.now());
        return toDto(user, kycOf(userId));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User user = find(userId);
        if (!ENCODER.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("INVALID_CREDENTIALS", "Current password is incorrect");
        }
        user.setPasswordHash(ENCODER.encode(req.newPassword()));
        user.setUpdatedAt(Instant.now());
        tokens.revokeAll(userId);
    }

    @Transactional
    public KycStatusDto submitKyc(Long userId, KycRequest req) {
        KycDetails kyc = kycOf(userId);
        if ("VERIFIED".equals(kyc.getStatus())) {
            throw ApiException.conflict("KYC_ALREADY_VERIFIED", "KYC is already verified");
        }
        if (kycRepo.existsByPanAndUserIdNot(req.pan(), userId)) {
            throw ApiException.conflict("PAN_TAKEN", "This PAN is linked to another account");
        }
        kyc.setPan(req.pan());
        kyc.setStatus("SUBMITTED");
        kyc.setSubmittedAt(Instant.now());
        kycRepo.save(kyc);
        return kycDto(kyc);
    }

    @Transactional(readOnly = true)
    public KycStatusDto kyc(Long userId) {
        return kycDto(kycOf(userId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> search(String q, String status, int page, int size) {
        Page<User> result = users.search(blankToNull(q), blankToNull(status),
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<Long, KycDetails> kycs = kycRepo.findAllById(result.getContent().stream().map(User::getId).toList())
                .stream().collect(Collectors.toMap(KycDetails::getUserId, Function.identity()));
        return PageResponse.of(result, u -> toDto(u, kycs.getOrDefault(u.getId(), new KycDetails())));
    }

    @Transactional
    public void setLocked(Long userId, boolean locked) {
        User user = find(userId);
        if ("ADMIN".equals(user.getRole())) throw ApiException.unprocessable("CANNOT_LOCK_ADMIN", "Admins cannot be locked");
        user.setStatus(locked ? "LOCKED" : "ACTIVE");
        user.setUpdatedAt(Instant.now());
        if (locked) tokens.revokeAll(userId);
    }

    @Transactional(readOnly = true)
    public UserStats stats() {
        long verified = kycRepo.findAll().stream().filter(k -> "VERIFIED".equals(k.getStatus())).count();
        return new UserStats(users.countByRole("INVESTOR"), users.countByRole("ADMIN"), verified);
    }

    private User find(Long userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
    }

    private KycDetails kycOf(Long userId) {
        return kycRepo.findById(userId).orElseGet(() -> {
            KycDetails k = new KycDetails();
            k.setUserId(userId);
            return kycRepo.save(k);
        });
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    static String maskPan(String pan) {
        return pan == null ? null : pan.substring(0, 5) + "****" + pan.substring(9);
    }

    private KycStatusDto kycDto(KycDetails k) {
        return new KycStatusDto(k.getStatus(), maskPan(k.getPan()), k.getSubmittedAt(), k.getVerifiedAt());
    }

    UserDto toDto(User u, KycDetails k) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getMobile(), u.getDateOfBirth(),
                List.of(u.getRole()), k.getStatus(), maskPan(k.getPan()), u.getStatus(), u.getCreatedAt());
    }
}
