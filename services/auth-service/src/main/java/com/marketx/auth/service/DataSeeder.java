package com.marketx.auth.service;

import com.marketx.auth.domain.KycDetails;
import com.marketx.auth.domain.User;
import com.marketx.auth.repo.KycRepository;
import com.marketx.auth.repo.UserRepository;
import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/**
 * First start only: creates the admin and five demo investors (KYC verified).
 * Demo investors are announced with demo=true so Wallet credits Rs 5,00,000 and
 * Portfolio creates starter holdings for them.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final KycRepository kycRepo;
    private final AccountService accounts;
    private final OutboxPublisher outbox;
    private final TransactionTemplate tx;
    private final String adminPassword;
    private final String demoPassword;

    public DataSeeder(UserRepository users, KycRepository kycRepo, AccountService accounts, OutboxPublisher outbox,
                      TransactionTemplate tx,
                      @Value("${marketx.seed.admin-password}") String adminPassword,
                      @Value("${marketx.seed.demo-password}") String demoPassword) {
        this.users = users;
        this.kycRepo = kycRepo;
        this.accounts = accounts;
        this.outbox = outbox;
        this.tx = tx;
        this.adminPassword = adminPassword;
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) return;
        tx.executeWithoutResult(status -> {
            User admin = accounts.createUser("MarketX Admin", "admin@marketx.dev", "9000000000",
                    LocalDate.of(1990, 1, 1), adminPassword, "ADMIN");
            verifiedKyc(admin.getId(), null);

            String[][] demo = {
                    {"Aarav Sharma", "9000000001", "DEMOA1001A"},
                    {"Diya Patel", "9000000002", "DEMOB1002B"},
                    {"Kabir Singh", "9000000003", "DEMOC1003C"},
                    {"Meera Iyer", "9000000004", "DEMOD1004D"},
                    {"Rohan Gupta", "9000000005", "DEMOE1005E"}};
            for (int i = 0; i < demo.length; i++) {
                User u = accounts.createUser(demo[i][0], "demo" + (i + 1) + "@marketx.dev", demo[i][1],
                        LocalDate.of(1995, 6, 15), demoPassword, "INVESTOR");
                verifiedKyc(u.getId(), demo[i][2]);
                outbox.publish(Topics.USER_REGISTERED, u.getId().toString(), "user.registered",
                        Map.of("userId", u.getId(), "fullName", u.getFullName(), "email", u.getEmail(),
                                "demo", true, "demoIndex", i + 1));
            }
        });
        log.info("Seeded admin@marketx.dev and demo1..demo5@marketx.dev");
    }

    private void verifiedKyc(Long userId, String pan) {
        KycDetails kyc = new KycDetails();
        kyc.setUserId(userId);
        kyc.setPan(pan);
        kyc.setStatus("VERIFIED");
        kyc.setSubmittedAt(Instant.now());
        kyc.setVerifiedAt(Instant.now());
        kycRepo.save(kyc);
    }
}
