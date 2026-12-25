package com.autopaymanager.repository;

import com.autopaymanager.entity.DetectionReviewStatus;
import com.autopaymanager.entity.SubscriptionDetection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionDetectionRepository extends JpaRepository<SubscriptionDetection, Long> {

    @Override
    @EntityGraph(attributePaths = {"user", "confirmedAutopay"})
    Optional<SubscriptionDetection> findById(Long id);

    @EntityGraph(attributePaths = {"user", "confirmedAutopay"})
    List<SubscriptionDetection> findByUserIdOrderByDetectedAtDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"user", "confirmedAutopay"})
    List<SubscriptionDetection> findByUserIdAndReviewStatusOrderByDetectedAtDescIdDesc(Long userId, DetectionReviewStatus status);

    long countByUserIdAndReviewStatus(Long userId, DetectionReviewStatus status);

    boolean existsByDedupeKey(String dedupeKey);

    void deleteByUserIdAndReviewStatus(Long userId, DetectionReviewStatus status);

    void deleteByUserId(Long userId);
}
