package com.marketx.ipo.web;

import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.ipo.service.IpoService;
import com.marketx.ipo.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class IpoController {

    private final IpoService ipos;

    public IpoController(IpoService ipos) {
        this.ipos = ipos;
    }

    // ---------------------------------------------------------------- public / investor

    @GetMapping("/api/v1/ipos")
    public List<IpoDto> list(@RequestParam(required = false) String status) {
        return ipos.list(status);
    }

    @GetMapping("/api/v1/ipos/my-bids")
    public List<BidDto> myBids(@CurrentUser AuthUser user) {
        return ipos.myBids(user.id());
    }

    @GetMapping("/api/v1/ipos/{id}")
    public IpoDto get(@PathVariable Long id) {
        return ipos.get(id, false);
    }

    @GetMapping("/api/v1/ipos/{id}/my-bid")
    public BidDto myBid(@CurrentUser AuthUser user, @PathVariable Long id) {
        return ipos.myBid(id, user.id());
    }

    @PostMapping("/api/v1/ipos/{id}/bids")
    @ResponseStatus(HttpStatus.CREATED)
    public BidDto bid(@CurrentUser AuthUser user, @PathVariable Long id, @Valid @RequestBody BidRequest request) {
        return ipos.placeBid(user, id, request);
    }

    @PutMapping("/api/v1/ipos/{id}/bids/me")
    public BidDto modify(@CurrentUser AuthUser user, @PathVariable Long id, @Valid @RequestBody BidRequest request) {
        return ipos.modifyBid(user, id, request);
    }

    @DeleteMapping("/api/v1/ipos/{id}/bids/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@CurrentUser AuthUser user, @PathVariable Long id) {
        ipos.withdrawBid(user, id);
    }

    // ---------------------------------------------------------------- admin

    @GetMapping("/api/v1/admin/ipos")
    public List<IpoDto> adminList(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        return ipos.adminList();
    }

    @GetMapping("/api/v1/admin/ipos/{id}")
    public IpoDto adminGet(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        return ipos.get(id, true);
    }

    @PostMapping("/api/v1/admin/ipos")
    @ResponseStatus(HttpStatus.CREATED)
    public IpoDto create(@CurrentUser AuthUser admin, @Valid @RequestBody CreateIpoRequest request) {
        admin.requireAdmin();
        return ipos.create(admin, request);
    }

    @PatchMapping("/api/v1/admin/ipos/{id}")
    public IpoDto update(@CurrentUser AuthUser admin, @PathVariable Long id, @Valid @RequestBody CreateIpoRequest request) {
        admin.requireAdmin();
        return ipos.update(id, request);
    }

    @PostMapping("/api/v1/admin/ipos/{id}/publish")
    public IpoDto publish(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        return ipos.publish(id);
    }

    /** Demo shortcut: close bidding now instead of waiting for the close date. */
    @PostMapping("/api/v1/admin/ipos/{id}/close-now")
    public IpoDto closeNow(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        return ipos.close(id);
    }

    /** Demo shortcut: run allotment now instead of waiting for the Camel route on allotment date. */
    @PostMapping("/api/v1/admin/ipos/{id}/allot-now")
    public AllotmentResult allotNow(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        return ipos.allot(id);
    }

    @PostMapping("/api/v1/admin/ipos/{id}/listing")
    public IpoDto listing(@CurrentUser AuthUser admin, @PathVariable Long id,
                          @Valid @RequestBody(required = false) ListingRequest request) {
        admin.requireAdmin();
        return ipos.list(id, request == null ? null : request.listingPrice());
    }

    @PostMapping("/api/v1/admin/ipos/{id}/cancel")
    public IpoDto cancel(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        return ipos.cancel(id);
    }

    @GetMapping("/api/v1/admin/ipos/{id}/bids")
    public List<BidDto> bids(@CurrentUser AuthUser admin, @PathVariable Long id) {
        admin.requireAdmin();
        return ipos.bidsFor(id);
    }

    // ---------------------------------------------------------------- internal (Integration / Camel)

    @GetMapping("/internal/ipos/due-allotment")
    public List<Long> due() {
        return ipos.dueForAllotment();
    }

    @PostMapping("/internal/ipos/{id}/allot")
    public AllotmentResult allot(@PathVariable Long id) {
        return ipos.allot(id);
    }
}
