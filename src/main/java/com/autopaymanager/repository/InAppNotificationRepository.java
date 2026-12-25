package com.autopaymanager.repository;

import com.autopaymanager.entity.InAppNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InAppNotificationRepository extends JpaRepository<InAppNotification, Long> {

    @Override
    @EntityGraph(attributePaths = {"user", "autopay", "reminder", "trial"})
    Optional<InAppNotification> findById(Long id);

    @EntityGraph(attributePaths = {"user", "autopay", "reminder", "trial"})
    List<InAppNotification> findByUserIdAndIsDismissedFalseOrderByCreatedAtDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"user", "autopay", "reminder", "trial"})
    List<InAppNotification> findByUserIdAndIsDismissedFalseAndIsReadFalseOrderByCreatedAtDescIdDesc(Long userId);

    long countByUserIdAndIsDismissedFalseAndIsReadFalse(Long userId);

    boolean existsByDedupeKey(String dedupeKey);
}
