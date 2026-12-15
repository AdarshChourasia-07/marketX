package com.marketx.notification.web;

import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.common.web.PageResponse;
import com.marketx.notification.service.NotificationService;
import com.marketx.notification.service.NotificationService.NotificationDto;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public PageResponse<NotificationDto> list(@CurrentUser AuthUser user,
                                              @RequestParam(defaultValue = "false") boolean unreadOnly,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return notifications.list(user.id(), unreadOnly, page, size);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unread(@CurrentUser AuthUser user) {
        return Map.of("count", notifications.unread(user.id()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@CurrentUser AuthUser user, @PathVariable Long id) {
        notifications.markRead(user.id(), id);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@CurrentUser AuthUser user) {
        notifications.markAllRead(user.id());
    }
}
