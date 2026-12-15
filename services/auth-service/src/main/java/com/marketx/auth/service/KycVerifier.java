package com.marketx.auth.service;

import com.marketx.auth.domain.KycDetails;
import com.marketx.auth.repo.KycRepository;
import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

/** Simulated KYC check (FR-AUTH-012): a submitted PAN is "verified" about 10 seconds later. */
@Component
public class KycVerifier {

    private static final Logger log = LoggerFactory.getLogger(KycVerifier.class);

    private final KycRepository kycRepo;
    private final OutboxPublisher outbox;

    public KycVerifier(KycRepository kycRepo, OutboxPublisher outbox) {
        this.kycRepo = kycRepo;
        this.outbox = outbox;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 10000)
    @Transactional
    public void verifyPending() {
        for (KycDetails kyc : kycRepo.findByStatusAndSubmittedAtBefore("SUBMITTED", Instant.now().minusSeconds(10))) {
            kyc.setStatus("VERIFIED");
            kyc.setVerifiedAt(Instant.now());
            outbox.publish(Topics.USER_KYC_VERIFIED, kyc.getUserId().toString(), "user.kyc-verified",
                    Map.of("userId", kyc.getUserId(), "verifiedAt", kyc.getVerifiedAt().toString()));
            log.info("KYC verified for user {}", kyc.getUserId());
        }
    }
}
