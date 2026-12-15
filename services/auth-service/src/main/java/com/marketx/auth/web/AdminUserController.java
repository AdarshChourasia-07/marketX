package com.marketx.auth.web;

import com.marketx.auth.service.AccountService;
import com.marketx.auth.web.Dtos.*;
import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.common.web.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final AccountService accounts;

    public AdminUserController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public PageResponse<UserDto> list(@CurrentUser AuthUser admin,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        admin.requireAdmin();
        return accounts.search(q, status, page, size);
    }

    @GetMapping("/stats")
    public UserStats stats(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        return accounts.stats();
    }

    @PostMapping("/{id}/lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lock(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        accounts.setLocked(id, true);
    }

    @PostMapping("/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlock(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        accounts.setLocked(id, false);
    }
}
