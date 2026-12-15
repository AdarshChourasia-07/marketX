package com.marketx.wallet.events;

import com.marketx.common.events.EventSupport;
import com.marketx.common.events.IncomingEvent;
import com.marketx.common.events.Topics;
import com.marketx.wallet.service.WalletService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** user.registered -> create a zero-balance wallet; demo investors also get Rs 5,00,000. */
@Component
public class UserRegisteredListener {

    private static final Logger log = LoggerFactory.getLogger(UserRegisteredListener.class);
    private static final BigDecimal DEMO_FUNDS = new BigDecimal("500000");

    private final EventSupport events;
    private final WalletService wallets;

    public UserRegisteredListener(EventSupport events, WalletService wallets) {
        this.events = events;
        this.wallets = wallets;
    }

    @KafkaListener(topics = Topics.USER_REGISTERED)
    @Transactional
    public void onUserRegistered(String message) {
        IncomingEvent event = events.parse(message);
        if (!events.firstTime(event)) return;
        long userId = event.data().path("userId").asLong();
        wallets.ensureWallet(userId);
        if (event.data().path("demo").asBoolean(false)) {
            wallets.add(userId, DEMO_FUNDS, "DEMO:" + userId, "Demo account funds");
        }
        log.info("Wallet ready for user {}", userId);
    }
}
