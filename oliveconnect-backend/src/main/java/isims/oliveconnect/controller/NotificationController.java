package isims.oliveconnect.controller;

import isims.oliveconnect.dto.NotificationDto;
import isims.oliveconnect.exception.NotificationNotFoundException;
import isims.oliveconnect.security.CurrentUserService;
import isims.oliveconnect.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Cloche de notifications de l'utilisateur connecté. Pas d'endpoint de création : les
 * notifications sont envoyées par les services métier via NotificationService.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notifications;
    private final CurrentUserService currentUser;

    public NotificationController(NotificationService notifications, CurrentUserService currentUser) {
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    /** Page de notifications, les plus récentes d'abord. */
    @GetMapping
    public PageResponse<NotificationDto> list(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(notifications.listForUser(currentUser.requireUserId(), page, size));
    }

    /** Badge de la cloche. */
    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        return Map.of("unread", notifications.countUnread(currentUser.requireUserId()));
    }

    @PatchMapping("/{id}/read")
    public NotificationDto markAsRead(@PathVariable String id) {
        return notifications.markAsRead(currentUser.requireUserId(), id);
    }

    @PatchMapping("/read-all")
    public Map<String, Long> markAllAsRead() {
        return Map.of("updated", notifications.markAllAsRead(currentUser.requireUserId()));
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound().build();
    }

    /** Forme JSON stable d'une page (Spring déconseille de sérialiser PageImpl directement). */
    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        static <T> PageResponse<T> of(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
        }
    }
}
