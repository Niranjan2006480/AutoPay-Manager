package com.autopaymanager.service;

import com.autopaymanager.dto.response.NotificationResponse;
import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.InAppNotification;
import com.autopaymanager.entity.NotificationType;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.User;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.exception.UnauthorizedAccessException;
import com.autopaymanager.repository.InAppNotificationRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final InAppNotificationRepository notificationRepository;

    public NotificationService(InAppNotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public InAppNotification createIdempotent(User user, Autopay autopay, Reminder reminder, FreeTrial trial,
                                              NotificationType type, String title, String message,
                                              LocalDate dueDate, BigDecimal amount, String currency,
                                              String dedupeKey) {
        if (user == null || title == null || message == null) {
            return null;
        }
        if (dedupeKey != null && !dedupeKey.isBlank() && notificationRepository.existsByDedupeKey(dedupeKey)) {
            return null;
        }
        InAppNotification n = new InAppNotification();
        n.setUser(user);
        n.setAutopay(autopay);
        n.setReminder(reminder);
        n.setTrial(trial);
        n.setNotificationType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setDueDate(dueDate);
        n.setAmount(amount);
        n.setCurrency(currency != null && !currency.isBlank() ? currency : "INR");
        n.setIsRead(Boolean.FALSE);
        n.setIsDismissed(Boolean.FALSE);
        n.setDedupeKey(dedupeKey);
        return notificationRepository.save(n);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotificationsForUser(Long userId, boolean unreadOnly) {
        List<InAppNotification> list = unreadOnly
                ? notificationRepository.findByUserIdAndIsDismissedFalseAndIsReadFalseOrderByCreatedAtDescIdDesc(userId)
                : notificationRepository.findByUserIdAndIsDismissedFalseOrderByCreatedAtDescIdDesc(userId);
        List<NotificationResponse> responses = new ArrayList<>();
        for (InAppNotification n : list) {
            responses.add(NotificationResponse.fromEntity(n));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsDismissedFalseAndIsReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId) {
        InAppNotification n = getOwnedNotification(notificationId, userId);
        n.setIsRead(Boolean.TRUE);
        n.setReadAt(LocalDateTime.now());
        return NotificationResponse.fromEntity(notificationRepository.save(n));
    }

    @Transactional
    public int markAllRead(Long userId) {
        List<InAppNotification> unread =
                notificationRepository.findByUserIdAndIsDismissedFalseAndIsReadFalseOrderByCreatedAtDescIdDesc(userId);
        LocalDateTime now = LocalDateTime.now();
        for (InAppNotification n : unread) {
            n.setIsRead(Boolean.TRUE);
            n.setReadAt(now);
        }
        if (!unread.isEmpty()) {
            notificationRepository.saveAll(unread);
        }
        return unread.size();
    }

    @Transactional
    public NotificationResponse dismiss(Long notificationId, Long userId) {
        InAppNotification n = getOwnedNotification(notificationId, userId);
        n.setIsDismissed(Boolean.TRUE);
        return NotificationResponse.fromEntity(notificationRepository.save(n));
    }

    private InAppNotification getOwnedNotification(Long notificationId, Long userId) {
        InAppNotification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));
        if (n.getUser() == null || !n.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Unauthorized: Notification does not belong to user id: " + userId);
        }
        return n;
    }
}
