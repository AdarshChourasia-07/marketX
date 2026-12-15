package com.marketx.integration.service;

import com.marketx.integration.domain.EodJobRun;
import com.marketx.integration.repo.EodJobRunRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Every Camel job writes one eod_job_runs row so admins can see what ran, when, and with what result. */
@Service
public class JobRunService {

    private final EodJobRunRepository runs;

    public JobRunService(EodJobRunRepository runs) {
        this.runs = runs;
    }

    @Transactional
    public Long start(String job, String key) {
        EodJobRun run = new EodJobRun();
        run.setJobName(job);
        run.setRunKey(key);
        run.setStatus("RUNNING");
        run.setStartedAt(Instant.now());
        return runs.save(run).getId();
    }

    @Transactional
    public void success(Long id, int in, int out, int errors, String errorDetail, String outputFile) {
        runs.findById(id).ifPresent(r -> {
            r.setStatus(errors > 0 && out == 0 ? "FAILED" : "SUCCESS");
            r.setRecordsIn(in);
            r.setRecordsOut(out);
            r.setErrorCount(errors);
            r.setErrorDetail(errorDetail);
            r.setOutputFile(outputFile);
            r.setFinishedAt(Instant.now());
        });
    }

    @Transactional
    public void failed(Long id, String error) {
        if (id == null) return;
        runs.findById(id).ifPresent(r -> {
            r.setStatus("FAILED");
            r.setErrorCount(r.getErrorCount() + 1);
            r.setErrorDetail(error == null ? "unknown error" : error.length() > 4000 ? error.substring(0, 4000) : error);
            r.setFinishedAt(Instant.now());
        });
    }
}
