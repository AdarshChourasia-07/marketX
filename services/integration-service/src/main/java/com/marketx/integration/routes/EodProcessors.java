package com.marketx.integration.routes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.marketx.integration.client.Clients;
import com.marketx.integration.domain.ContractNote;
import com.marketx.integration.repo.ContractNoteRepository;
import com.marketx.integration.service.JobRunService;
import org.apache.camel.Exchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Plain Java steps used by the Camel routes in {@link EodRoutes}. */
@Component
public class EodProcessors {

    public record UserNote(Long userId, LocalDate tradeDate, List<Clients.Execution> trades) {}

    private final ObjectMapper mapper;
    private final Clients clients;
    private final JobRunService jobs;
    private final ContractNoteRepository notes;
    private final String filesDir;

    public EodProcessors(ObjectMapper mapper, Clients clients, JobRunService jobs, ContractNoteRepository notes,
                         @Value("${marketx.files-dir}") String filesDir) {
        this.mapper = mapper;
        this.clients = clients;
        this.jobs = jobs;
        this.notes = notes;
        this.filesDir = filesDir;
    }

    /** market.closed event JSON -> header "tradeDate". */
    public void readTradeDate(Exchange ex) throws Exception {
        JsonNode root = mapper.readTree(ex.getIn().getBody(String.class));
        ex.getIn().setHeader("tradeDate", root.path("data").path("tradeDate").asText());
    }

    // ------------------------------------------------------------------ bhavcopy

    public void buildBhavcopy(Exchange ex) {
        String date = ex.getIn().getHeader("tradeDate", String.class);
        Long run = jobs.start("BHAVCOPY", date);
        ex.getIn().setHeader("jobRunId", run);
        List<Clients.EodRow> rows = clients.eodSummary(date);
        StringBuilder csv = new StringBuilder("SYMBOL,NAME,SERIES,OPEN,HIGH,LOW,CLOSE,PREV_CLOSE,CHANGE_PCT,VOLUME,TURNOVER,TRADE_DATE\n");
        for (Clients.EodRow r : rows) {
            BigDecimal pct = r.prevClose().signum() == 0 ? BigDecimal.ZERO
                    : r.close().subtract(r.prevClose()).multiply(BigDecimal.valueOf(100))
                    .divide(r.prevClose(), 2, java.math.RoundingMode.HALF_UP);
            csv.append(r.symbol()).append(',').append(quote(r.name())).append(',').append(r.series()).append(',')
                    .append(r.open()).append(',').append(r.high()).append(',').append(r.low()).append(',')
                    .append(r.close()).append(',').append(r.prevClose()).append(',').append(pct).append(',')
                    .append(r.volume()).append(',').append(r.turnover()).append(',').append(date).append('\n');
        }
        String fileName = "BHAV_" + date.replace("-", "") + ".csv";
        ex.getIn().setHeader(Exchange.FILE_NAME, fileName);
        ex.getIn().setHeader("recordCount", rows.size());
        ex.getIn().setBody(csv.toString());
    }

    public void bhavcopyDone(Exchange ex) {
        int count = ex.getIn().getHeader("recordCount", Integer.class);
        jobs.success(ex.getIn().getHeader("jobRunId", Long.class), count, count, 0, null,
                "bhavcopy/" + ex.getIn().getHeader(Exchange.FILE_NAME, String.class));
    }

    // ------------------------------------------------------------------ contract notes

    /** Loads the day's executions and groups them by investor (one contract note each). */
    public void loadExecutions(Exchange ex) {
        String date = ex.getIn().getHeader("tradeDate", String.class);
        Long run = jobs.start("CONTRACT_NOTES", date);
        ex.getIn().setHeader("jobRunId", run);
        List<Clients.Execution> all = clients.executions(date);
        Map<Long, List<Clients.Execution>> byUser = new LinkedHashMap<>();
        for (Clients.Execution e : all) byUser.computeIfAbsent(e.userId(), k -> new ArrayList<>()).add(e);
        List<UserNote> list = new ArrayList<>();
        byUser.forEach((user, trades) -> list.add(new UserNote(user, LocalDate.parse(date), trades)));
        ex.getIn().setHeader("recordCount", all.size());
        ex.getIn().setHeader("noteCount", list.size());
        ex.getIn().setBody(list);
    }

    /** One investor's note: CSV body + file name; also records it so the investor can download it. */
    @Transactional
    public void buildContractNote(Exchange ex) {
        UserNote note = ex.getIn().getBody(UserNote.class);
        String date = note.tradeDate().toString();
        StringBuilder csv = new StringBuilder();
        csv.append("MARKETX CONTRACT NOTE (SIMULATED)\n");
        csv.append("Client ID,").append(note.userId()).append('\n');
        csv.append("Trade date,").append(date).append("\n\n");
        csv.append("ORDER_ID,TIME_UTC,SYMBOL,SIDE,QUANTITY,PRICE,GROSS,BROKERAGE,STT,EXCHANGE_FEE,GST,STAMP_DUTY,TOTAL_CHARGES,NET_AMOUNT\n");
        BigDecimal buy = BigDecimal.ZERO, sell = BigDecimal.ZERO, charges = BigDecimal.ZERO;
        for (Clients.Execution t : note.trades()) {
            Clients.Charges c = t.charges();
            csv.append(t.id()).append(',').append(t.executedAt()).append(',').append(t.symbol()).append(',')
                    .append(t.side()).append(',').append(t.quantity()).append(',').append(t.fillPrice()).append(',')
                    .append(t.grossAmount()).append(',').append(c.brokerage()).append(',').append(c.stt()).append(',')
                    .append(c.exchange()).append(',').append(c.gst()).append(',').append(c.stamp()).append(',')
                    .append(c.total()).append(',').append(t.netAmount()).append('\n');
            if ("BUY".equals(t.side())) buy = buy.add(t.grossAmount());
            else sell = sell.add(t.grossAmount());
            charges = charges.add(c.total());
        }
        csv.append("\nTotal buy value,").append(buy).append('\n');
        csv.append("Total sell value,").append(sell).append('\n');
        csv.append("Total charges,").append(charges).append('\n');
        csv.append("Net obligation,").append(sell.subtract(buy).subtract(charges)).append('\n');

        String relative = date + "/CN_" + note.userId() + "_" + date.replace("-", "") + ".csv";
        ContractNote row = notes.findByUserIdAndTradeDate(note.userId(), note.tradeDate()).orElseGet(ContractNote::new);
        row.setUserId(note.userId());
        row.setTradeDate(note.tradeDate());
        row.setFilePath(filesDir + "/contract-notes/" + relative);
        row.setTradeCount(note.trades().size());
        row.setBuyValue(buy);
        row.setSellValue(sell);
        row.setTotalCharges(charges);
        row.setCreatedAt(Instant.now());
        notes.save(row);

        ex.getIn().setHeader(Exchange.FILE_NAME, relative);
        ex.getIn().setBody(csv.toString());
    }

    public void contractNotesDone(Exchange ex) {
        jobs.success(ex.getIn().getHeader("jobRunId", Long.class), ex.getIn().getHeader("recordCount", Integer.class),
                ex.getIn().getHeader("noteCount", Integer.class), 0, null,
                "contract-notes/" + ex.getIn().getHeader("tradeDate", String.class));
    }

    public void markFailed(Exchange ex) {
        Exception cause = ex.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class);
        jobs.failed(ex.getIn().getHeader("jobRunId", Long.class), cause == null ? null : cause.getMessage());
    }

    static String quote(String s) {
        return s == null ? "" : "\"" + s.replace("\"", "'") + "\"";
    }
}
