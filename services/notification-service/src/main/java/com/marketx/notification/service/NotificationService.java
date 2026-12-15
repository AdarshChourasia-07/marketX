package com.marketx.notification.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.web.PageResponse;
import com.marketx.notification.domain.Notification;
import com.marketx.notification.repo.NotificationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

@Service
public class NotificationService {

    public record NotificationDto(Long id, String type, String title, String message, String link,
                                  boolean read, Instant createdAt) {}

    private final NotificationRepository repo;
    private final SimpMessagingTemplate broker;

    public NotificationService(NotificationRepository repo, SimpMessagingTemplate broker) {
        this.repo = repo;
        this.broker = broker;
    }

    /** Stores a notification and pushes it to the user's open browser tabs after the transaction commits. */
    @Transactional
    public void notify(Long userId, String type, String title, String message, String link, String sourceEvent) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message.length() > 500 ? message.substring(0, 500) : message);
        n.setLink(link);
        n.setSourceEvent(sourceEvent);
        n.setCreatedAt(Instant.now());
        repo.save(n);
        NotificationDto dto = toDto(n);
        afterCommit(() -> broker.convertAndSendToUser(userId.toString(), "/queue/notifications", dto));
    }

    /** Lightweight order status push used by the Orders page to refresh without polling. */
    public void pushOrderUpdate(Long userId, Map<String, Object> payload) {
        afterCommit(() -> broker.convertAndSendToUser(userId.toString(), "/queue/orders", payload));
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> list(Long userId, boolean unreadOnly, int page, int size) {
        PageRequest pr = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(unreadOnly ? repo.findByUserIdAndReadFalse(userId, pr) : repo.findByUserId(userId, pr), this::toDto);
    }

    @Transactional(readOnly = true)
    public long unread(Long userId) {
        return repo.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        Notification n = repo.findById(id).filter(x -> x.getUserId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "Notification not found"));
        if (!n.isRead()) {
            n.setRead(true);
            n.setReadAt(Instant.now());
        }
    }

    @Transactional
    public void markAllRead(Long userId) {
        repo.markAllRead(userId, Instant.now());
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeOld() {
        repo.deleteOlderThan(Instant.now().minus(90, ChronoUnit.DAYS));
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(), n.isRead(), n.getCreatedAt());
    }
}
