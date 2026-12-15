package com.marketx.integration.routes;

import org.apache.camel.Exchange;
import org.apache.camel.LoggingLevel;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

/**
 * Apache Camel routes - the integration layer of MarketX (Architecture doc, section 2).
 *
 *  eod-trigger      Kafka mx.market.closed -> bhavcopy + contract notes
 *  bhavcopy         Market EOD summary -> files/bhavcopy/BHAV_yyyyMMdd.csv
 *  contract-notes   Order executions -> split per investor -> files/contract-notes/<date>/CN_<user>_<date>.csv
 *  ipo-allotment    every minute: IPOs due -> IPO service runs BR-05 -> files/ipo/ALLOT_<symbol>_<id>.csv
 *  company-upload   CSV dropped in files/inbox/companies -> Market creates companies -> processed/ or failed/
 */
@Component
public class EodRoutes extends RouteBuilder {

    private final EodProcessors eod;
    private final IpoAndUploadProcessors ipoAndUpload;

    public EodRoutes(EodProcessors eod, IpoAndUploadProcessors ipoAndUpload) {
        this.eod = eod;
        this.ipoAndUpload = ipoAndUpload;
    }

    @Override
    public void configure() {
        onException(Exception.class)
                .handled(true)
                .process(eod::markFailed)
                .log(LoggingLevel.ERROR, "Route ${routeId} failed: ${exception.message}");

        // ---- end of day, triggered by the market closing
        from("kafka:mx.market.closed?groupId=integration-camel&autoOffsetReset=earliest")
                .routeId("eod-trigger")
                .process(eod::readTradeDate)
                .log("End of day received for ${header.tradeDate}")
                .to("direct:eod-run");

        // also callable from the admin "re-run EOD" button
        from("direct:eod-run")
                .routeId("eod-run")
                .multicast().stopOnException()
                .to("direct:bhavcopy", "direct:contract-notes");

        from("direct:bhavcopy")
                .routeId("bhavcopy")
                .process(eod::buildBhavcopy)
                .to("file:{{marketx.files-dir}}/bhavcopy?fileExist=Override")
                .process(eod::bhavcopyDone)
                .log("Bhavcopy written: ${header.CamelFileName} (${header.recordCount} symbols)");

        from("direct:contract-notes")
                .routeId("contract-notes")
                .process(eod::loadExecutions)
                .split(body())
                    .process(eod::buildContractNote)
                    .to("file:{{marketx.files-dir}}/contract-notes?fileExist=Override")
                .end()
                .process(eod::contractNotesDone)
                .log("Contract notes written for ${header.tradeDate}: ${header.noteCount} investors");

        // ---- IPO allotment on allotment date
        from("timer:ipo-allotment?period=60000&delay=45000")
                .routeId("ipo-allotment")
                .process(ipoAndUpload::findDueIpos)
                .split(body())
                    .process(ipoAndUpload::allot)
                    .to("file:{{marketx.files-dir}}/ipo?fileExist=Override")
                    .log("IPO allotment file written: ${header.CamelFileName}")
                .end();

        // ---- bulk company upload (drop a CSV into files/inbox/companies)
        from("file:{{marketx.files-dir}}/inbox/companies?include=.*\\.csv&readLock=changed"
                + "&move=../processed/${date:now:yyyyMMdd-HHmmss}-${file:name}&moveFailed=../failed/${file:name}")
                .routeId("company-upload")
                .convertBodyTo(String.class)
                .unmarshal().csv()
                .process(ipoAndUpload::uploadCompanies)
                .choice()
                    .when(header("uploadErrors").isNotNull())
                        .setBody(header("uploadErrors"))
                        .setHeader(Exchange.FILE_NAME, simple("${file:onlyname.noext}.err.txt"))
                        .to("file:{{marketx.files-dir}}/inbox/failed")
                .end()
                .log("Company upload processed: ${file:name}");
    }
}
