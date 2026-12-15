package com.marketx.wallet.web;

import com.marketx.wallet.service.WalletService;
import com.marketx.wallet.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Service-to-service API used by Order and IPO. Protected by the internal key filter. */
@RestController
@RequestMapping("/internal")
public class InternalWalletController {

    private final WalletService wallets;

    public InternalWalletController(WalletService wallets) {
        this.wallets = wallets;
    }

    @GetMapping("/wallets/{userId}")
    public WalletDto wallet(@PathVariable Long userId) {
        return wallets.view(userId);
    }

    @PostMapping("/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    public BlockDto block(@Valid @RequestBody BlockRequest request) {
        return wallets.block(request.userId(), request.reference(), request.amount(), request.description());
    }

    @PostMapping("/blocks/{reference}/debit")
    public BlockDto debit(@PathVariable String reference, @Valid @RequestBody DebitRequest request) {
        return wallets.debit(reference, request.amount(), request.releaseRemainder(), request.description());
    }

    @PostMapping("/blocks/{reference}/release")
    public BlockDto release(@PathVariable String reference, @RequestBody(required = false) ReleaseRequest request) {
        return wallets.release(reference, request == null ? null : request.amount(),
                request == null ? null : request.description());
    }

    @PatchMapping("/blocks/{reference}")
    public BlockDto adjust(@PathVariable String reference, @Valid @RequestBody AdjustRequest request) {
        return wallets.adjust(reference, request.amount());
    }

    @PostMapping("/credits")
    @ResponseStatus(HttpStatus.CREATED)
    public LedgerDto credit(@Valid @RequestBody CreditRequest request) {
        return wallets.credit(request.userId(), request.reference(), request.amount(), request.description());
    }
}
