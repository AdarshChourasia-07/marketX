package com.marketx.integration.client;

import com.marketx.common.client.InternalClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Integration owns no business rules: it asks the owning services for data and actions. */
@Component
public class Clients {

    public record EodRow(String symbol, String name, String series, BigDecimal open, BigDecimal high, BigDecimal low,
                         BigDecimal close, BigDecimal prevClose, long volume, BigDecimal turnover) {}

    public record Charges(BigDecimal brokerage, BigDecimal stt, BigDecimal exchange, BigDecimal gst,
                          BigDecimal stamp, BigDecimal total) {}

    public record Execution(Long id, String symbol, String side, int quantity, BigDecimal fillPrice,
                            BigDecimal grossAmount, Charges charges, BigDecimal netAmount, LocalDate tradeDate,
                            Instant executedAt, Long userId) {}

    public record AllotmentRow(Long bidId, Long userId, int lotsApplied, int lotsAllotted, int sharesAllotted,
                               BigDecimal amountDebited, BigDecimal amountReleased) {}

    public record AllotmentResult(Long ipoId, String symbol, BigDecimal issuePrice, int lotSize, long lotsOffered,
                                  long lotsBid, int applicants, List<AllotmentRow> rows) {}

    private final RestClient market;
    private final RestClient order;
    private final RestClient ipo;

    public Clients(InternalClientFactory factory,
                   @Value("${marketx.services.market}") String marketUrl,
                   @Value("${marketx.services.order}") String orderUrl,
                   @Value("${marketx.services.ipo}") String ipoUrl) {
        this.market = factory.create(marketUrl);
        this.order = factory.create(orderUrl);
        this.ipo = factory.create(ipoUrl);
    }

    public List<EodRow> eodSummary(String date) {
        return market.get().uri(b -> b.path("/internal/eod/summary").queryParam("date", date).build())
                .retrieve().body(new ParameterizedTypeReference<List<EodRow>>() {});
    }

    public List<Execution> executions(String date) {
        return order.get().uri(b -> b.path("/internal/executions").queryParam("date", date).build())
                .retrieve().body(new ParameterizedTypeReference<List<Execution>>() {});
    }

    public List<Long> iposDueForAllotment() {
        return ipo.get().uri("/internal/ipos/due-allotment").retrieve().body(new ParameterizedTypeReference<List<Long>>() {});
    }

    public AllotmentResult allot(Long ipoId) {
        return ipo.post().uri("/internal/ipos/{id}/allot", ipoId).retrieve().body(AllotmentResult.class);
    }

    public void createCompany(Map<String, Object> company) {
        market.post().uri("/internal/companies").body(company).retrieve().toBodilessEntity();
    }
}
