package com.marketx.ipo.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.common.web.AuthUser;
import com.marketx.ipo.client.Clients;
import com.marketx.ipo.domain.Allotment;
import com.marketx.ipo.domain.Ipo;
import com.marketx.ipo.domain.IpoBid;
import com.marketx.ipo.repo.AllotmentRepository;
import com.marketx.ipo.repo.IpoBidRepository;
import com.marketx.ipo.repo.IpoRepository;
import com.marketx.ipo.web.Dtos.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class IpoService {

    private static final Logger log = LoggerFactory.getLogger(IpoService.class);

    private final IpoRepository ipos;
    private final IpoBidRepository bids;
    private final AllotmentRepository allotments;
    private final Clients clients;
    private final OutboxPublisher outbox;
    private final TransactionTemplate tx;

    public IpoService(IpoRepository ipos, IpoBidRepository bids, AllotmentRepository allotments, Clients clients,
                      OutboxPublisher outbox, TransactionTemplate tx) {
        this.ipos = ipos;
        this.bids = bids;
        this.allotments = allotments;
        this.clients = clients;
        this.outbox = outbox;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ public queries

    @Transactional(readOnly = true)
    public List<IpoDto> list(String status) {
        List<Ipo> rows = status == null || status.isBlank()
                ? ipos.findByStatusInOrderByOpenDateDesc(List.of("UPCOMING", "OPEN", "CLOSED", "ALLOTTED", "LISTED"))
                : ipos.findByStatusInOrderByOpenDateDesc(Arrays.stream(status.toUpperCase().split(",")).toList());
        return rows.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<IpoDto> adminList() {
        return ipos.findAllByOrderByIdDesc().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public IpoDto get(Long id, boolean admin) {
        Ipo ipo = find(id);
        if (!admin && ("DRAFT".equals(ipo.getStatus()) || "CANCELLED".equals(ipo.getStatus()))) {
            throw ApiException.notFound("IPO_NOT_FOUND", "IPO not found");
        }
        return toDto(ipo);
    }

    @Transactional(readOnly = true)
    public BidDto myBid(Long ipoId, Long userId) {
        Ipo ipo = find(ipoId);
        return bids.findByIpoIdAndUserId(ipoId, userId).map(b -> toDto(b, ipo, allotments.findById(b.getId()).orElse(null)))
                .orElseThrow(() -> ApiException.notFound("BID_NOT_FOUND", "You have not applied for this IPO"));
    }

    @Transactional(readOnly = true)
    public List<BidDto> myBids(Long userId) {
        List<IpoBid> mine = bids.findByUserIdOrderByIdDesc(userId);
        Map<Long, Ipo> byId = ipos.findAllById(mine.stream().map(IpoBid::getIpoId).toList()).stream()
                .collect(Collectors.toMap(Ipo::getId, Function.identity()));
        return mine.stream().map(b -> toDto(b, byId.get(b.getIpoId()), allotments.findById(b.getId()).orElse(null))).toList();
    }

    @Transactional(readOnly = true)
    public List<BidDto> bidsFor(Long ipoId) {
        Ipo ipo = find(ipoId);
        return bids.findByIpoIdOrderByIdAsc(ipoId).stream()
                .map(b -> toDto(b, ipo, allotments.findById(b.getId()).orElse(null))).toList();
    }

    // ------------------------------------------------------------------ bidding

    public BidDto placeBid(AuthUser user, Long ipoId, BidRequest req) {
        user.requireInvestor();
        user.requireKycVerified();
        Ipo ipo = find(ipoId);
        BigDecimal price = validateBid(ipo, req);
        IpoBid existing = bids.findByIpoIdAndUserId(ipoId, user.id()).orElse(null);
        if (existing != null && !"WITHDRAWN".equals(existing.getStatus())) {
            throw ApiException.conflict("BID_EXISTS", "You have already applied. Modify your bid instead.");
        }
        BigDecimal amount = amount(ipo, req.lots(), price);
        IpoBid bid = existing != null ? existing : new IpoBid();
        bid.setIpoId(ipoId);
        bid.setUserId(user.id());
        String ref = bid.reference();
        clients.block(user.id(), ref, amount, "Blocked for IPO: " + ipo.getCompanyName());
        try {
            return tx.execute(s -> {
                bid.setLots(req.lots());
                bid.setBidPrice(price);
                bid.setCutOff(req.cutOff());
                bid.setBlockedAmount(amount);
                bid.setStatus("ACTIVE");
                if (bid.getCreatedAt() == null) bid.setCreatedAt(Instant.now());
                bid.setUpdatedAt(Instant.now());
                IpoBid saved = bids.save(bid);
                refreshSubscription(ipoId);
                return toDto(saved, ipo, null);
            });
        } catch (RuntimeException e) {
            safeRelease(ref, "IPO bid could not be saved, funds released");
            throw e;
        }
    }

    public BidDto modifyBid(AuthUser user, Long ipoId, BidRequest req) {
        Ipo ipo = find(ipoId);
        BigDecimal price = validateBid(ipo, req);
        IpoBid bid = activeBid(ipoId, user.id());
        BigDecimal amount = amount(ipo, req.lots(), price);
        clients.adjust(bid.reference(), amount);
        return tx.execute(s -> {
            IpoBid b = bids.findById(bid.getId()).orElseThrow();
            b.setLots(req.lots());
            b.setBidPrice(price);
            b.setCutOff(req.cutOff());
            b.setBlockedAmount(amount);
            b.setUpdatedAt(Instant.now());
            refreshSubscription(ipoId);
            return toDto(b, ipo, null);
        });
    }

    public void withdrawBid(AuthUser user, Long ipoId) {
        Ipo ipo = find(ipoId);
        if (!"OPEN".equals(ipo.getStatus())) throw ApiException.unprocessable("IPO_NOT_OPEN", "Bids can only be withdrawn while the IPO is open");
        IpoBid bid = activeBid(ipoId, user.id());
        clients.release(bid.reference(), "IPO bid withdrawn: " + ipo.getCompanyName());
        tx.executeWithoutResult(s -> {
            IpoBid b = bids.findById(bid.getId()).orElseThrow();
            b.setStatus("WITHDRAWN");
            b.setUpdatedAt(Instant.now());
            refreshSubscription(ipoId);
        });
    }

    private BigDecimal validateBid(Ipo ipo, BidRequest req) {
        if (!"OPEN".equals(ipo.getStatus())) throw ApiException.unprocessable("IPO_NOT_OPEN", "This IPO is not open for bidding");
        if (req.lots() < 1 || req.lots() > ipo.getMaxLotsRetail()) {
            throw ApiException.unprocessable("LOTS_OUT_OF_RANGE", "Apply for 1 to " + ipo.getMaxLotsRetail() + " lots");
        }
        BigDecimal price = req.cutOff() ? ipo.getPriceBandHigh() : req.bidPrice();
        if (price == null || price.compareTo(ipo.getPriceBandLow()) < 0 || price.compareTo(ipo.getPriceBandHigh()) > 0) {
            throw ApiException.unprocessable("PRICE_OUTSIDE_BAND",
                    "Bid between Rs " + ipo.getPriceBandLow() + " and Rs " + ipo.getPriceBandHigh());
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    private IpoBid activeBid(Long ipoId, Long userId) {
        return bids.findByIpoIdAndUserId(ipoId, userId).filter(b -> "ACTIVE".equals(b.getStatus()))
                .orElseThrow(() -> ApiException.notFound("BID_NOT_FOUND", "No active bid for this IPO"));
    }

    private static BigDecimal amount(Ipo ipo, int lots, BigDecimal price) {
        return Money.round(price.multiply(BigDecimal.valueOf((long) lots * ipo.getLotSize())));
    }

    private void refreshSubscription(Long ipoId) {
        Ipo ipo = ipos.findById(ipoId).orElseThrow();
        ipo.setLotsBidTotal(bids.activeLots(ipoId));
        ipo.setApplicants((int) bids.activeApplicants(ipoId));
        ipo.setUpdatedAt(Instant.now());
    }

    // ------------------------------------------------------------------ admin lifecycle

    @Transactional
    public IpoDto create(AuthUser admin, CreateIpoRequest req) {
        String symbol = req.symbol().toUpperCase();
        Clients.Company company = clients.company(symbol);
        if (!"UNLISTED".equals(company.status())) {
            throw ApiException.unprocessable("COMPANY_NOT_UNLISTED", symbol + " is already listed");
        }
        if (ipos.existsBySymbolAndStatusNot(symbol, "CANCELLED")) {
            throw ApiException.conflict("IPO_EXISTS", "An IPO for " + symbol + " already exists");
        }
        Ipo ipo = new Ipo();
        ipo.setSymbol(symbol);
        ipo.setCompanyName(company.name());
        ipo.setSector(company.sector());
        ipo.setDescription(company.description());
        apply(ipo, req);
        ipo.setCreatedBy(admin.id());
        ipo.setCreatedAt(Instant.now());
        ipo.setUpdatedAt(Instant.now());
        return toDto(ipos.save(ipo));
    }

    @Transactional
    public IpoDto update(Long id, CreateIpoRequest req) {
        Ipo ipo = find(id);
        if (!"DRAFT".equals(ipo.getStatus())) throw ApiException.unprocessable("IPO_NOT_DRAFT", "Only draft IPOs can be edited");
        apply(ipo, req);
        ipo.setUpdatedAt(Instant.now());
        return toDto(ipo);
    }

    private void apply(Ipo ipo, CreateIpoRequest req) {
        if (req.priceBandHigh().compareTo(req.priceBandLow()) < 0
                || req.priceBandHigh().compareTo(req.priceBandLow().multiply(new BigDecimal("1.20"))) > 0) {
            throw ApiException.unprocessable("INVALID_PRICE_BAND", "Band high must be between band low and 120% of it");
        }
        LocalDate today = Ist.today();
        if (req.openDate().isBefore(today) || req.closeDate().isBefore(req.openDate())
                || req.allotmentDate().isBefore(req.closeDate()) || req.listingDate().isBefore(req.allotmentDate())) {
            throw ApiException.unprocessable("INVALID_IPO_DATES", "Dates must run: open (today or later) <= close <= allotment <= listing");
        }
        if (req.sharesOffered() < req.lotSize()) {
            throw ApiException.unprocessable("VALIDATION_FAILED", "Shares offered must be at least one lot");
        }
        ipo.setPriceBandLow(req.priceBandLow());
        ipo.setPriceBandHigh(req.priceBandHigh());
        ipo.setLotSize(req.lotSize());
        ipo.setSharesOffered(req.sharesOffered() - (req.sharesOffered() % req.lotSize()));
        ipo.setMaxLotsRetail(req.maxLotsRetail() == null ? 13 : req.maxLotsRetail());
        ipo.setOpenDate(req.openDate());
        ipo.setCloseDate(req.closeDate());
        ipo.setAllotmentDate(req.allotmentDate());
        ipo.setListingDate(req.listingDate());
    }

    @Transactional
    public IpoDto publish(Long id) {
        Ipo ipo = find(id);
        if (!"DRAFT".equals(ipo.getStatus())) throw ApiException.unprocessable("IPO_NOT_DRAFT", "Only draft IPOs can be published");
        ipo.setStatus(ipo.getOpenDate().isAfter(Ist.today()) ? "UPCOMING" : "OPEN");
        ipo.setUpdatedAt(Instant.now());
        return toDto(ipo);
    }

    /** Ends bidding: issue price = band high (v1 rule); bids below it are ineligible and released. */
    public IpoDto close(Long id) {
        Ipo ipo = find(id);
        if (!"OPEN".equals(ipo.getStatus())) throw ApiException.unprocessable("IPO_NOT_OPEN", "Only open IPOs can be closed");
        BigDecimal issue = ipo.getPriceBandHigh();
        for (IpoBid b : bids.findByIpoIdAndStatus(id, "ACTIVE")) {
            if (b.getBidPrice().compareTo(issue) < 0) {
                safeRelease(b.reference(), "IPO bid below issue price, funds released");
                tx.executeWithoutResult(s -> {
                    IpoBid x = bids.findById(b.getId()).orElseThrow();
                    x.setStatus("INELIGIBLE");
                    x.setUpdatedAt(Instant.now());
                });
            }
        }
        return tx.execute(s -> {
            Ipo x = find(id);
            x.setIssuePrice(issue);
            x.setStatus("CLOSED");
            x.setUpdatedAt(Instant.now());
            refreshSubscription(id);
            log.info("IPO {} closed at issue price {}", x.getSymbol(), issue);
            return toDto(x);
        });
    }

    /**
     * BR-05 allotment, then settlement: allotted amount is debited from each block and the rest released.
     * Safe to re-run: bids that already have an allotment row are skipped.
     */
    public AllotmentResult allot(Long id) {
        Ipo ipo = find(id);
        if (!"CLOSED".equals(ipo.getStatus())) {
            throw ApiException.unprocessable("IPO_NOT_CLOSED", "Allotment runs only after the IPO closes");
        }
        List<IpoBid> eligible = bids.findByIpoIdAndStatus(id, "ACTIVE");
        Map<Long, Integer> plan = AllotmentCalculator.allot(eligible, ipo.lotsOffered(), id);
        List<AllotmentRow> rows = new ArrayList<>();
        for (IpoBid b : eligible) {
            int lots = plan.getOrDefault(b.getId(), 0);
            int shares = lots * ipo.getLotSize();
            BigDecimal debit = Money.round(ipo.getIssuePrice().multiply(BigDecimal.valueOf(shares)));
            BigDecimal released = b.getBlockedAmount().subtract(debit).max(BigDecimal.ZERO);
            if (allotments.existsById(b.getId())) continue;
            if (shares > 0) clients.debit(b.reference(), debit, "IPO allotment: " + shares + " shares of " + ipo.getSymbol());
            else clients.release(b.reference(), "IPO not allotted: " + ipo.getCompanyName() + ", funds released");
            tx.executeWithoutResult(s -> {
                Allotment a = new Allotment();
                a.setBidId(b.getId());
                a.setIpoId(id);
                a.setUserId(b.getUserId());
                a.setLotsAllotted(lots);
                a.setSharesAllotted(shares);
                a.setAmountDebited(debit);
                a.setAmountReleased(released);
                a.setAllottedAt(Instant.now());
                allotments.save(a);
                IpoBid x = bids.findById(b.getId()).orElseThrow();
                x.setStatus(shares > 0 ? "ALLOTTED" : "NOT_ALLOTTED");
                x.setUpdatedAt(Instant.now());
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ipoId", id);
                data.put("bidId", b.getId());
                data.put("userId", b.getUserId());
                data.put("symbol", ipo.getSymbol());
                data.put("companyName", ipo.getCompanyName());
                data.put("lotsApplied", b.getLots());
                data.put("lotsAllotted", lots);
                data.put("sharesAllotted", shares);
                data.put("issuePrice", ipo.getIssuePrice());
                data.put("amountDebited", debit);
                data.put("amountReleased", released);
                outbox.publish(Topics.IPO_ALLOTTED, b.getUserId().toString(), "ipo.allotted", data);
            });
            rows.add(new AllotmentRow(b.getId(), b.getUserId(), b.getLots(), lots, shares, debit, released));
        }
        tx.executeWithoutResult(s -> {
            Ipo x = find(id);
            x.setStatus("ALLOTTED");
            x.setUpdatedAt(Instant.now());
        });
        log.info("IPO {} allotted: {} applicants", ipo.getSymbol(), rows.size());
        return new AllotmentResult(id, ipo.getSymbol(), ipo.getIssuePrice(), ipo.getLotSize(), ipo.lotsOffered(),
                ipo.getLotsBidTotal(), rows.size(), rows);
    }

    /** The stock starts trading: Market lists it, Portfolio credits allotted shares (both via ipo.listed). */
    @Transactional
    public IpoDto list(Long id, BigDecimal listingPrice) {
        Ipo ipo = find(id);
        if (!"ALLOTTED".equals(ipo.getStatus())) throw ApiException.unprocessable("IPO_NOT_ALLOTTED", "Run allotment before listing");
        BigDecimal price = listingPrice != null ? Money.toTick(listingPrice)
                : Money.toTick(ipo.getIssuePrice().multiply(BigDecimal.valueOf(0.95 + new Random().nextDouble() * 0.35)));
        ipo.setListingPrice(price);
        ipo.setStatus("LISTED");
        ipo.setUpdatedAt(Instant.now());
        List<Map<String, Object>> credited = allotments.findByIpoId(id).stream()
                .filter(a -> a.getSharesAllotted() > 0)
                .map(a -> Map.<String, Object>of("userId", a.getUserId(), "shares", a.getSharesAllotted())).toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ipoId", id);
        data.put("symbol", ipo.getSymbol());
        data.put("companyName", ipo.getCompanyName());
        data.put("issuePrice", ipo.getIssuePrice());
        data.put("listingPrice", price);
        data.put("listedAt", Instant.now().toString());
        data.put("allotments", credited);
        outbox.publish(Topics.IPO_LISTED, ipo.getSymbol(), "ipo.listed", data);
        return toDto(ipo);
    }

    public IpoDto cancel(Long id) {
        Ipo ipo = find(id);
        if (List.of("ALLOTTED", "LISTED", "CANCELLED").contains(ipo.getStatus())) {
            throw ApiException.unprocessable("IPO_NOT_CANCELLABLE", "This IPO can no longer be cancelled");
        }
        for (IpoBid b : bids.findByIpoIdAndStatus(id, "ACTIVE")) {
            safeRelease(b.reference(), "IPO cancelled: " + ipo.getCompanyName() + ", funds released");
            tx.executeWithoutResult(s -> {
                IpoBid x = bids.findById(b.getId()).orElseThrow();
                x.setStatus("CANCELLED");
                x.setUpdatedAt(Instant.now());
            });
        }
        return tx.execute(s -> {
            Ipo x = find(id);
            x.setStatus("CANCELLED");
            x.setUpdatedAt(Instant.now());
            refreshSubscription(id);
            return toDto(x);
        });
    }

    @Transactional(readOnly = true)
    public List<Long> dueForAllotment() {
        return ipos.findByStatusAndAllotmentDateLessThanEqual("CLOSED", Ist.today()).stream().map(Ipo::getId).toList();
    }

    // ------------------------------------------------------------------ date-driven status changes

    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    public void advanceByDate() {
        LocalDate today = Ist.today();
        for (Ipo ipo : ipos.findByStatusAndOpenDateLessThanEqual("UPCOMING", today)) {
            tx.executeWithoutResult(s -> {
                Ipo x = find(ipo.getId());
                x.setStatus("OPEN");
                x.setUpdatedAt(Instant.now());
            });
            log.info("IPO {} is now open", ipo.getSymbol());
        }
        for (Ipo ipo : ipos.findByStatusAndCloseDateLessThan("OPEN", today)) {
            try {
                close(ipo.getId());
            } catch (Exception e) {
                log.error("Could not close IPO {}: {}", ipo.getSymbol(), e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private void safeRelease(String reference, String description) {
        try {
            clients.release(reference, description);
        } catch (Exception e) {
            log.error("Release of {} failed: {}", reference, e.getMessage());
        }
    }

    private Ipo find(Long id) {
        return ipos.findById(id).orElseThrow(() -> ApiException.notFound("IPO_NOT_FOUND", "IPO not found"));
    }

    IpoDto toDto(Ipo i) {
        long offered = i.lotsOffered();
        BigDecimal times = offered == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(i.getLotsBidTotal()).divide(BigDecimal.valueOf(offered), 2, RoundingMode.HALF_UP);
        BigDecimal gain = i.getListingPrice() == null || i.getIssuePrice() == null ? null
                : i.getListingPrice().subtract(i.getIssuePrice()).multiply(BigDecimal.valueOf(100))
                .divide(i.getIssuePrice(), 2, RoundingMode.HALF_UP);
        return new IpoDto(i.getId(), i.getSymbol(), i.getCompanyName(), i.getSector(), i.getDescription(),
                i.getPriceBandLow(), i.getPriceBandHigh(), i.getLotSize(),
                i.getPriceBandHigh().multiply(BigDecimal.valueOf(i.getLotSize())), i.getMaxLotsRetail(), i.getSharesOffered(),
                Money.round(i.getPriceBandHigh().multiply(BigDecimal.valueOf(i.getSharesOffered()))),
                i.getOpenDate(), i.getCloseDate(), i.getAllotmentDate(), i.getListingDate(), i.getIssuePrice(),
                i.getListingPrice(), gain, i.getStatus(), new Subscription(offered, i.getLotsBidTotal(), times, i.getApplicants()));
    }

    BidDto toDto(IpoBid b, Ipo ipo, Allotment a) {
        AllotmentDto allot = a == null ? null
                : new AllotmentDto(a.getLotsAllotted(), a.getSharesAllotted(), a.getAmountDebited(), a.getAmountReleased(), a.getAllottedAt());
        return new BidDto(b.getId(), b.getIpoId(), ipo == null ? null : ipo.getSymbol(), ipo == null ? null : ipo.getCompanyName(),
                ipo == null ? null : ipo.getStatus(), b.getUserId(), b.getLots(), ipo == null ? 0 : b.getLots() * ipo.getLotSize(),
                b.getBidPrice(), b.isCutOff(), b.getBlockedAmount(), b.getStatus(), allot, b.getCreatedAt());
    }
}
