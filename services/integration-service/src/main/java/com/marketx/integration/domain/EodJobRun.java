package com.marketx.integration.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "eod_job_runs")
@Getter
@Setter
@NoArgsConstructor
public class EodJobRun {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** BHAVCOPY, CONTRACT_NOTES, IPO_ALLOTMENT, COMPANY_UPLOAD */
    @Column(name = "job_name", nullable = false, length = 40)
    private String jobName;

    /** Trade date, IPO id or file name. */
    @Column(name = "run_key", nullable = false, length = 100)
    private String runKey;

    /** RUNNING, SUCCESS, FAILED */
    @Column(nullable = false, length = 10)
    private String status;

    @Column(name = "records_in", nullable = false)
    private int recordsIn;

    @Column(name = "records_out", nullable = false)
    private int recordsOut;

    @Column(name = "error_count", nullable = false)
    private int errorCount;

    @Column(name = "error_detail", columnDefinition = "TEXT")
    private String errorDetail;

    @Column(name = "output_file", length = 300)
    private String outputFile;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;
}
