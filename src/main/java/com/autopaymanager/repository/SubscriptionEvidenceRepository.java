package com.autopaymanager.repository;

import com.autopaymanager.entity.SubscriptionEvidence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionEvidenceRepository extends JpaRepository<SubscriptionEvidence, Long> {

    List<SubscriptionEvidence> findByDetectionIdAndUserIdOrderByCreatedAtDescIdDesc(Long detectionId, Long userId);

    void deleteByUserId(Long userId);
}
