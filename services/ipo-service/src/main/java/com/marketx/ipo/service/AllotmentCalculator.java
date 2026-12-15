package com.marketx.ipo.service;

import com.marketx.ipo.domain.IpoBid;

import java.util.*;

/**
 * BR-05, a pure function so it is easy to unit test.
 *  - Undersubscribed: everyone gets what they applied for.
 *  - More applicants than lots: a lottery picks winners, one lot each.
 *  - Otherwise: everyone gets one lot, the rest is shared in proportion, leftovers by lottery.
 * The random draw is seeded with the IPO id, so re-running gives the same answer.
 */
public final class AllotmentCalculator {

    private AllotmentCalculator() {}

    public static Map<Long, Integer> allot(List<IpoBid> bids, long lotsOffered, long seed) {
        Map<Long, Integer> result = new HashMap<>();
        if (bids.isEmpty() || lotsOffered <= 0) return result;
        long totalBid = bids.stream().mapToLong(IpoBid::getLots).sum();
        Random random = new Random(seed);

        if (totalBid <= lotsOffered) {
            bids.forEach(b -> result.put(b.getId(), b.getLots()));
            return result;
        }

        List<IpoBid> shuffled = new ArrayList<>(bids);
        shuffled.sort(Comparator.comparing(IpoBid::getId));
        Collections.shuffle(shuffled, random);

        if (bids.size() >= lotsOffered) {
            for (int i = 0; i < shuffled.size(); i++) result.put(shuffled.get(i).getId(), i < lotsOffered ? 1 : 0);
            return result;
        }

        long remaining = lotsOffered - bids.size();
        long extraDemand = totalBid - bids.size();
        long given = 0;
        for (IpoBid b : bids) {
            long extra = (b.getLots() - 1) * remaining / extraDemand;
            result.put(b.getId(), (int) (1 + extra));
            given += extra;
        }
        long leftover = remaining - given;
        for (IpoBid b : shuffled) {
            if (leftover <= 0) break;
            if (result.get(b.getId()) < b.getLots()) {
                result.merge(b.getId(), 1, Integer::sum);
                leftover--;
            }
        }
        return result;
    }
}
