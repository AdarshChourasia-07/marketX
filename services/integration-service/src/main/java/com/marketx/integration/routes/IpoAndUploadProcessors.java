package com.marketx.integration.routes;

import com.marketx.common.error.ApiException;
import com.marketx.integration.client.Clients;
import com.marketx.integration.service.JobRunService;
import org.apache.camel.Exchange;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class IpoAndUploadProcessors {

    private final Clients clients;
    private final JobRunService jobs;

    public IpoAndUploadProcessors(Clients clients, JobRunService jobs) {
        this.clients = clients;
        this.jobs = jobs;
    }

    // ------------------------------------------------------------------ IPO allotment

    public void findDueIpos(Exchange ex) {
        ex.getIn().setBody(clients.iposDueForAllotment());
    }

    /** Asks IPO service to run BR-05 for one IPO and turns the result into the allotment file. */
    public void allot(Exchange ex) {
        Long ipoId = ex.getIn().getBody(Long.class);
        Long run = jobs.start("IPO_ALLOTMENT", "IPO-" + ipoId);
        ex.getIn().setHeader("jobRunId", run);
        Clients.AllotmentResult r = clients.allot(ipoId);
        StringBuilder csv = new StringBuilder();
        csv.append("IPO,").append(r.symbol()).append(",ISSUE_PRICE,").append(r.issuePrice()).append(",LOT_SIZE,")
                .append(r.lotSize()).append(",LOTS_OFFERED,").append(r.lotsOffered()).append(",LOTS_BID,").append(r.lotsBid()).append('\n');
        csv.append("BID_ID,USER_ID,LOTS_APPLIED,LOTS_ALLOTTED,SHARES_ALLOTTED,AMOUNT_DEBITED,AMOUNT_RELEASED\n");
        for (Clients.AllotmentRow row : r.rows()) {
            csv.append(row.bidId()).append(',').append(row.userId()).append(',').append(row.lotsApplied()).append(',')
                    .append(row.lotsAllotted()).append(',').append(row.sharesAllotted()).append(',')
                    .append(row.amountDebited()).append(',').append(row.amountReleased()).append('\n');
        }
        String file = "ALLOT_" + r.symbol() + "_" + ipoId + ".csv";
        ex.getIn().setHeader(Exchange.FILE_NAME, file);
        ex.getIn().setBody(csv.toString());
        jobs.success(run, r.rows().size(), r.rows().size(), 0, null, "ipo/" + file);
    }

    // ------------------------------------------------------------------ company CSV upload

    /**
     * Body = rows from camel-csv. Expected header:
     * symbol,name,sector,faceValue,totalShares,description
     * Valid rows become UNLISTED companies in Market; invalid rows are reported in a .err file.
     */
    public void uploadCompanies(Exchange ex) {
        @SuppressWarnings("unchecked")
        List<List<String>> rows = ex.getIn().getBody(List.class);
        String fileName = ex.getIn().getHeader(Exchange.FILE_NAME_ONLY, String.class);
        Long run = jobs.start("COMPANY_UPLOAD", fileName == null ? "upload" : fileName);
        List<String> errors = new ArrayList<>();
        int created = 0, total = 0;
        for (int i = 0; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            if (i == 0 && !r.isEmpty() && r.get(0).trim().equalsIgnoreCase("symbol")) continue;
            if (r.isEmpty() || (r.size() == 1 && r.get(0).isBlank())) continue;
            total++;
            try {
                if (r.size() < 5) throw new IllegalArgumentException("expected at least 5 columns");
                Map<String, Object> company = new LinkedHashMap<>();
                company.put("symbol", r.get(0).trim().toUpperCase());
                company.put("name", r.get(1).trim());
                company.put("sector", r.get(2).trim().toUpperCase());
                company.put("faceValue", new BigDecimal(r.get(3).trim()));
                company.put("totalShares", Long.parseLong(r.get(4).trim()));
                if (r.size() > 5) company.put("description", r.get(5).trim());
                clients.createCompany(company);
                created++;
            } catch (ApiException e) {
                errors.add("Line " + (i + 1) + ": " + e.getCode() + " - " + e.getMessage());
            } catch (Exception e) {
                errors.add("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        jobs.success(run, total, created, errors.size(), errors.isEmpty() ? null : String.join("\n", errors), null);
        ex.getIn().setHeader("uploadErrors", errors.isEmpty() ? null : String.join("\n", errors));
    }
}
