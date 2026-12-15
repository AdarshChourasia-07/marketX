package com.marketx.auth.web;

import com.marketx.auth.service.AccountService;
import com.marketx.auth.service.TokenService;
import com.marketx.auth.web.Dtos.*;
import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {

    private final AccountService accounts;
    private final TokenService tokens;

    public UserController(AccountService accounts, TokenService tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @GetMapping
    public UserDto me(@CurrentUser AuthUser user) {
        return accounts.me(user.id());
    }

    @PatchMapping
    public UserDto update(@CurrentUser AuthUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return accounts.updateProfile(user.id(), request);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@CurrentUser AuthUser user, @Valid @RequestBody ChangePasswordRequest request) {
        accounts.changePassword(user.id(), request);
    }

    @GetMapping("/kyc")
    public KycStatusDto kyc(@CurrentUser AuthUser user) {
        return accounts.kyc(user.id());
    }

    @PostMapping("/kyc")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public KycStatusDto submitKyc(@CurrentUser AuthUser user, @Valid @RequestBody KycRequest request) {
        user.requireInvestor();
        return accounts.submitKyc(user.id(), request);
    }

    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(@CurrentUser AuthUser user) {
        tokens.revokeAll(user.id());
    }
}
