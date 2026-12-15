package com.marketx.wallet.web;

import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.common.web.PageResponse;
import com.marketx.common.web.UserHeaders;
import com.marketx.wallet.service.WalletService;
import com.marketx.wallet.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/wallet")
public class WalletController {

    private final WalletService wallets;

    public WalletController(WalletService wallets) {
        this.wallets = wallets;
    }

    @GetMapping
    public WalletDto wallet(@CurrentUser AuthUser user) {
        return wallets.view(user.id());
    }

    @PostMapping("/add")
    @ResponseStatus(HttpStatus.CREATED)
    public LedgerDto add(@CurrentUser AuthUser user, @Valid @RequestBody AmountRequest request,
                         @RequestHeader(value = UserHeaders.IDEMPOTENCY_KEY, required = false) String key) {
        user.requireInvestor();
        return wallets.add(user.id(), request.amount(), key, null);
    }

    @PostMapping("/withdraw")
    @ResponseStatus(HttpStatus.CREATED)
    public LedgerDto withdraw(@CurrentUser AuthUser user, @Valid @RequestBody AmountRequest request,
                              @RequestHeader(value = UserHeaders.IDEMPOTENCY_KEY, required = false) String key) {
        user.requireInvestor();
        user.requireKycVerified();
        return wallets.withdraw(user.id(), request.amount(), key);
    }

    @GetMapping("/ledger")
    public PageResponse<LedgerDto> ledger(@CurrentUser AuthUser user,
                                          @RequestParam(required = false) String type,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return wallets.ledger(user.id(), type, from, to, page, size);
    }

    @GetMapping(value = "/ledger/export.csv")
    public ResponseEntity<String> export(@CurrentUser AuthUser user,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"marketx-statement.csv\"")
                .body(wallets.ledgerCsv(user.id(), from, to));
    }
}
