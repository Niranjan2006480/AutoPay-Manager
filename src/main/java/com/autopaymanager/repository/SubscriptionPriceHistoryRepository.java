package com.autopaymanager.repository;

import com.autopaymanager.entity.SubscriptionPriceHistory;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionPriceHistoryRepository extends JpaRepository<SubscriptionPriceHistory, Long> {

    @EntityGraph(attributePaths = {"autopay", "user"})
    List<SubscriptionPriceHistory> findByAutopayIdAndUserIdOrderByChangedAtDescIdDesc(Long autopayId, Long userId);

    @EntityGraph(attributePaths = {"autopay", "user"})
    List<SubscriptionPriceHistory> findByUserIdOrderByChangedAtDescIdDesc(Long userId);
}
