package com.marketx.wallet.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.common.web.PageResponse;
import com.marketx.wallet.domain.FundBlock;
import com.marketx.wallet.domain.LedgerEntry;
import com.marketx.wallet.domain.Wallet;
import com.marketx.wallet.repo.FundBlockRepository;
import com.marketx.wallet.repo.LedgerRepository;
import com.marketx.wallet.repo.WalletRepository;
import com.marketx.wallet.web.Dtos.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every change to money happens here and writes a ledger row in the same transaction.
 * The wallet row is locked (SELECT ... FOR UPDATE) for each change so concurrent
 * orders can never overspend.
 */
@Service
public class WalletService {

    static final BigDecimal MIN_TXN = new BigDecimal("100");
    static final BigDecimal MAX_ADD = new BigDecimal("1000000");
    static final BigDecimal DAILY_ADD_LIMIT = new BigDecimal("2500000");

    private final WalletRepository wallets;
    private final FundBlockRepository blocks;
    private final LedgerRepository ledger;
    private final OutboxPublisher outbox;

    public WalletService(WalletRepository wallets, FundBlockRepository blocks, LedgerRepository ledger,
                         OutboxPublisher outbox) {
        this.wallets = wallets;
        this.blocks = blocks;
        this.ledger = ledger;
        this.outbox = outbox;
    }

    // ------------------------------------------------------------------ wallet lifecycle

    /** Creates the wallet if it does not exist yet (signup event may still be in flight). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void ensureWallet(Long userId) {
        if (wallets.findByUserId(userId).isPresent()) return;
        Wallet w = new Wallet();
        w.setUserId(userId);
        w.setCreatedAt(Instant.now());
        w.setUpdatedAt(Instant.now());
        try {
            wallets.saveAndFlush(w);
        } catch (DataIntegrityViolationException raced) {
            // created concurrently by another request - fine
        }
    }

    private Wallet lock(Long userId) {
        return wallets.lockByUserId(userId).orElseGet(() -> {
            ensureWallet(userId);
            return wallets.lockByUserId(userId).orElseThrow();
        });
    }

    @Transactional(readOnly = true)
    public WalletDto view(Long userId) {
        return wallets.findByUserId(userId).map(this::toDto)
                .orElse(new WalletDto(userId, BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2),
                        BigDecimal.ZERO.setScale(2), "INR", null));
    }

    // ------------------------------------------------------------------ public operations

    @Transactional
    public LedgerDto add(Long userId, BigDecimal amount, String idempotencyKey, String description) {
        String reference = "ADD:" + requireKey(idempotencyKey);
        var existing = ledger.findFirstByReferenceAndEntryType(reference, "ADD");
        if (existing.isPresent()) return toDto(existing.get());

        amount = Money.round(amount);
        if (amount.compareTo(MIN_TXN) < 0 || amount.compareTo(MAX_ADD) > 0) {
            throw ApiException.badRequest("AMOUNT_OUT_OF_RANGE", "Add between Rs 100 and Rs 10,00,000 per request");
        }
        Wallet w = lock(userId);
        Instant startOfDay = LocalDate.now(Ist.ZONE).atStartOfDay(Ist.ZONE).toInstant();
        if (!idempotencyKey.startsWith("DEMO:")
                && ledger.sumAddedSince(w.getId(), startOfDay).add(amount).compareTo(DAILY_ADD_LIMIT) > 0) {
            throw ApiException.badRequest("DAILY_LIMIT_EXCEEDED", "Daily add-money limit is Rs 25,00,000");
        }
        w.setTotalBalance(w.getTotalBalance().add(amount));
        LedgerEntry e = record(w, "ADD", amount, reference, description == null ? "Added money" : description);
        publishUpdated(w, e);
        return toDto(e);
    }

    @Transactional
    public LedgerDto withdraw(Long userId, BigDecimal amount, String idempotencyKey) {
        String reference = "WDL:" + requireKey(idempotencyKey);
        var existing = ledger.findFirstByReferenceAndEntryType(reference, "WITHDRAW");
        if (existing.isPresent()) return toDto(existing.get());

        amount = Money.round(amount);
        if (amount.compareTo(MIN_TXN) < 0) {
            throw ApiException.badRequest("AMOUNT_OUT_OF_RANGE", "Minimum withdrawal is Rs 100");
        }
        Wallet w = lock(userId);
        if (w.available().compareTo(amount) < 0) {
            throw ApiException.unprocessable("INSUFFICIENT_BALANCE", "Available balance is lower than the withdrawal amount");
        }
        w.setTotalBalance(w.getTotalBalance().subtract(amount));
        LedgerEntry e = record(w, "WITHDRAW", amount, reference, "Withdrawn to bank account");
        publishUpdated(w, e);
        return toDto(e);
    }

    @Transactional(readOnly = true)
    public PageResponse<LedgerDto> ledger(Long userId, String type, LocalDate from, LocalDate to, int page, int size) {
        Wallet w = wallets.findByUserId(userId).orElse(null);
        if (w == null) return new PageResponse<>(List.of(), page, size, 0, 0);
        Instant fromI = from == null ? null : from.atStartOfDay(Ist.ZONE).toInstant();
        Instant toI = to == null ? null : to.plusDays(1).atStartOfDay(Ist.ZONE).toInstant();
        return PageResponse.of(ledger.search(w.getId(), type == null || type.isBlank() ? null : type, fromI, toI,
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "id"))), this::toDto);
    }

    @Transactional(readOnly = true)
    public String ledgerCsv(Long userId, LocalDate from, LocalDate to) {
        StringBuilder csv = new StringBuilder("date_utc,type,amount,total_after,blocked_after,reference,description\n");
        wallets.findByUserId(userId).ifPresent(w -> {
            Instant f = (from == null ? Ist.today().minusDays(30) : from).atStartOfDay(Ist.ZONE).toInstant();
            Instant t = (to == null ? Ist.today() : to).plusDays(1).atStartOfDay(Ist.ZONE).toInstant();
            for (LedgerEntry e : ledger.range(w.getId(), f, t)) {
                csv.append(e.getCreatedAt()).append(',').append(e.getEntryType()).append(',')
                        .append(e.getAmount()).append(',').append(e.getTotalAfter()).append(',')
                        .append(e.getBlockedAfter()).append(',').append(e.getReference()).append(',')
                        .append('"').append(e.getDescription() == null ? "" : e.getDescription().replace("\"", "'")).append("\"\n");
            }
        });
        return csv.toString();
    }

    // ------------------------------------------------------------------ internal operations (Order, IPO)

    @Transactional
    public BlockDto block(Long userId, String reference, BigDecimal amount, String description) {
        amount = Money.round(amount);
        Wallet w = lock(userId);
        FundBlock b = blocks.findByReference(reference).orElse(null);
        if (b != null) {
            if ("ACTIVE".equals(b.getStatus())) return toDto(b, w);        // retry of the same call
            if ("SETTLED".equals(b.getStatus())) throw ApiException.conflict("BLOCK_SETTLED", "This block was already settled");
            // RELEASED earlier (e.g. withdrawn IPO bid): re-activate with the new amount
        }
        if (w.available().compareTo(amount) < 0) {
            throw ApiException.unprocessable("INSUFFICIENT_BALANCE", "Available balance is lower than the required amount");
        }
        if (b == null) {
            b = new FundBlock();
            b.setWalletId(w.getId());
            b.setReference(reference);
            b.setCreatedAt(Instant.now());
        }
        b.setAmount(amount);
        b.setRemaining(amount);
        b.setDebited(BigDecimal.ZERO);
        b.setStatus("ACTIVE");
        b.setUpdatedAt(Instant.now());
        blocks.save(b);
        w.setBlockedBalance(w.getBlockedBalance().add(amount));
        record(w, "BLOCK", amount, reference, description == null ? "Blocked for " + label(reference) : description);
        return toDto(b, w);
    }

    @Transactional
    public BlockDto debit(String reference, BigDecimal amount, boolean releaseRemainder, String description) {
        amount = Money.round(amount);
        FundBlock b = blocks.findByReference(reference)
                .orElseThrow(() -> ApiException.notFound("BLOCK_NOT_FOUND", "No funds are blocked for " + reference));
        Wallet w = wallets.lockById(b.getWalletId()).orElseThrow();
        if (!"ACTIVE".equals(b.getStatus())) return toDto(b, w);           // already settled: idempotent
        if (amount.compareTo(b.getRemaining()) > 0) {
            throw ApiException.unprocessable("AMOUNT_EXCEEDS_BLOCK", "Debit is larger than the blocked amount");
        }
        w.setTotalBalance(w.getTotalBalance().subtract(amount));
        w.setBlockedBalance(w.getBlockedBalance().subtract(amount));
        b.setRemaining(b.getRemaining().subtract(amount));
        b.setDebited(b.getDebited().add(amount));
        record(w, "DEBIT", amount, reference, description == null ? "Paid for " + label(reference) : description);
        if (releaseRemainder && b.getRemaining().signum() > 0) {
            BigDecimal rest = b.getRemaining();
            w.setBlockedBalance(w.getBlockedBalance().subtract(rest));
            b.setRemaining(BigDecimal.ZERO);
            record(w, "RELEASE", rest, reference, "Unused amount released for " + label(reference));
        }
        if (b.getRemaining().signum() == 0) b.setStatus("SETTLED");
        b.setUpdatedAt(Instant.now());
        return toDto(b, w);
    }

    @Transactional
    public BlockDto release(String reference, BigDecimal amount, String description) {
        FundBlock b = blocks.findByReference(reference)
                .orElseThrow(() -> ApiException.notFound("BLOCK_NOT_FOUND", "No funds are blocked for " + reference));
        Wallet w = wallets.lockById(b.getWalletId()).orElseThrow();
        if (!"ACTIVE".equals(b.getStatus())) return toDto(b, w);
        BigDecimal rel = amount == null ? b.getRemaining() : Money.round(amount).min(b.getRemaining());
        if (rel.signum() > 0) {
            w.setBlockedBalance(w.getBlockedBalance().subtract(rel));
            b.setRemaining(b.getRemaining().subtract(rel));
            record(w, "RELEASE", rel, reference, description == null ? "Released for " + label(reference) : description);
        }
        if (b.getRemaining().signum() == 0) b.setStatus(b.getDebited().signum() > 0 ? "SETTLED" : "RELEASED");
        b.setUpdatedAt(Instant.now());
        return toDto(b, w);
    }

    /** Changes an ACTIVE block to a new total (used when an IPO bid is modified). */
    @Transactional
    public BlockDto adjust(String reference, BigDecimal newAmount) {
        newAmount = Money.round(newAmount);
        FundBlock b = blocks.findByReference(reference)
                .orElseThrow(() -> ApiException.notFound("BLOCK_NOT_FOUND", "No funds are blocked for " + reference));
        Wallet w = wallets.lockById(b.getWalletId()).orElseThrow();
        if (!"ACTIVE".equals(b.getStatus())) throw ApiException.conflict("BLOCK_NOT_ACTIVE", "Block is no longer active");
        BigDecimal delta = newAmount.subtract(b.getRemaining());
        if (delta.signum() > 0) {
            if (w.available().compareTo(delta) < 0) {
                throw ApiException.unprocessable("INSUFFICIENT_BALANCE", "Available balance is lower than the required amount");
            }
            w.setBlockedBalance(w.getBlockedBalance().add(delta));
            record(w, "BLOCK", delta, reference, "Additional amount blocked for " + label(reference));
        } else if (delta.signum() < 0) {
            w.setBlockedBalance(w.getBlockedBalance().add(delta));
            record(w, "RELEASE", delta.negate(), reference, "Partly released for " + label(reference));
        }
        b.setAmount(newAmount);
        b.setRemaining(newAmount);
        b.setUpdatedAt(Instant.now());
        return toDto(b, w);
    }

    @Transactional
    public LedgerDto credit(Long userId, String reference, BigDecimal amount, String description) {
        var existing = ledger.findFirstByReferenceAndEntryType(reference, "CREDIT");
        if (existing.isPresent()) return toDto(existing.get());
        Wallet w = lock(userId);
        w.setTotalBalance(w.getTotalBalance().add(Money.round(amount)));
        return toDto(record(w, "CREDIT", Money.round(amount), reference,
                description == null ? "Received for " + label(reference) : description));
    }

    // ------------------------------------------------------------------ helpers

    private LedgerEntry record(Wallet w, String type, BigDecimal amount, String reference, String description) {
        w.setUpdatedAt(Instant.now());
        LedgerEntry e = new LedgerEntry();
        e.setWalletId(w.getId());
        e.setEntryType(type);
        e.setAmount(amount);
        e.setTotalAfter(w.getTotalBalance());
        e.setBlockedAfter(w.getBlockedBalance());
        e.setReference(reference);
        e.setDescription(description);
        e.setCreatedAt(Instant.now());
        return ledger.save(e);
    }

    private void publishUpdated(Wallet w, LedgerEntry e) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", w.getUserId());
        data.put("entryType", e.getEntryType());
        data.put("amount", e.getAmount());
        data.put("total", w.getTotalBalance());
        data.put("blocked", w.getBlockedBalance());
        data.put("available", w.available());
        data.put("reference", e.getReference());
        outbox.publish(Topics.WALLET_UPDATED, w.getUserId().toString(), "wallet.updated", data);
    }

    private static String requireKey(String key) {
        if (key == null || key.isBlank()) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required");
        }
        return key.length() > 50 ? key.substring(0, 50) : key;
    }

    /** "ORDER:9812" -> "order #9812", "IPO:12:1042" -> "IPO bid #12". */
    static String label(String reference) {
        String[] p = reference.split(":");
        if (p[0].equals("ORDER") && p.length > 1) return "order #" + p[1];
        if (p[0].equals("IPO") && p.length > 1) return "IPO bid #" + p[1];
        return reference;
    }

    private WalletDto toDto(Wallet w) {
        return new WalletDto(w.getUserId(), w.getTotalBalance(), w.getBlockedBalance(), w.available(), "INR", w.getUpdatedAt());
    }

    private LedgerDto toDto(LedgerEntry e) {
        return new LedgerDto(e.getId(), e.getEntryType(), e.getAmount(), e.getTotalAfter(), e.getBlockedAfter(),
                e.getTotalAfter().subtract(e.getBlockedAfter()), e.getReference(), e.getDescription(), e.getCreatedAt());
    }

    private BlockDto toDto(FundBlock b, Wallet w) {
        return new BlockDto(b.getReference(), b.getAmount(), b.getRemaining(), b.getDebited(), b.getStatus(), w.available());
    }
}
