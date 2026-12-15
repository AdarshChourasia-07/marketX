package com.marketx.ipo.service;

import com.marketx.ipo.domain.IpoBid;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AllotmentCalculatorTest {

    private static IpoBid bid(long id, int lots) {
        IpoBid b = new IpoBid();
        b.setId(id);
        b.setLots(lots);
        return b;
    }

    private static int total(Map<Long, Integer> result) {
        return result.values().stream().mapToInt(Integer::intValue).sum();
    }

    @Test
    @DisplayName("No bids: nothing is allotted")
    void noBids() {
        assertThat(AllotmentCalculator.allot(List.of(), 100, 1)).isEmpty();
    }

    @Test
    @DisplayName("Undersubscribed: everyone gets every lot they applied for")
    void undersubscribedGivesFullAllotment() {
        Map<Long, Integer> result = AllotmentCalculator.allot(List.of(bid(1, 2), bid(2, 3)), 10, 42);

        assertThat(result).isEqualTo(Map.of(1L, 2, 2L, 3));
    }

    @Test
    @DisplayName("More applicants than lots: a lottery gives one lot to exactly that many people")
    void moreApplicantsThanLotsUsesLottery() {
        List<IpoBid> bids = List.of(bid(1, 2), bid(2, 2), bid(3, 2), bid(4, 2), bid(5, 2));

        Map<Long, Integer> result = AllotmentCalculator.allot(bids, 3, 42);

        assertThat(result).hasSize(5);
        assertThat(total(result)).isEqualTo(3);
        assertThat(result.values()).allMatch(lots -> lots == 0 || lots == 1);
    }

    @Test
    @DisplayName("Oversubscribed: everyone gets at least one lot, nobody more than applied, all lots used")
    void oversubscribedSharesProportionally() {
        List<IpoBid> bids = List.of(bid(1, 1), bid(2, 5), bid(3, 10));

        Map<Long, Integer> result = AllotmentCalculator.allot(bids, 8, 42);

        assertThat(total(result)).isEqualTo(8);
        for (IpoBid b : bids) {
            assertThat(result.get(b.getId())).isBetween(1, b.getLots());
        }
        // a bigger application never gets fewer lots than a smaller one
        assertThat(result.get(3L)).isGreaterThanOrEqualTo(result.get(2L));
    }

    @Test
    @DisplayName("Same IPO (same seed): re-running the allotment gives the same result")
    void sameSeedIsRepeatable() {
        List<IpoBid> bids = List.of(bid(1, 1), bid(2, 5), bid(3, 10), bid(4, 4));

        assertThat(AllotmentCalculator.allot(bids, 9, 7)).isEqualTo(AllotmentCalculator.allot(bids, 9, 7));
    }
}
