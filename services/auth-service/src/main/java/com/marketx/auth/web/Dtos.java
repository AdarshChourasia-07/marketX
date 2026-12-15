package com.marketx.auth.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    public static final String PASSWORD_RULE = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,64}$";
    public static final String PASSWORD_MESSAGE = "8-64 characters with upper case, lower case, a digit and a special character";

    public record SignupRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "^[6-9]\\d{9}$", message = "10-digit Indian mobile number") String mobile,
            @NotNull @Past LocalDate dateOfBirth,
            @NotBlank @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String password) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Pattern(regexp = "^[6-9]\\d{9}$", message = "10-digit Indian mobile number") String mobile) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String newPassword) {}

    public record KycRequest(
            @NotBlank @Pattern(regexp = "^[A-Z]{5}[0-9]{4}[A-Z]$", message = "PAN format is AAAAA9999A") String pan) {}

    public record UserDto(Long id, String fullName, String email, String mobile, LocalDate dateOfBirth,
                          List<String> roles, String kycStatus, String panMasked, String status, Instant createdAt) {}

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserDto user) {}

    public record KycStatusDto(String status, String panMasked, Instant submittedAt, Instant verifiedAt) {}

    public record UserStats(long investors, long admins, long kycVerified) {}
}
