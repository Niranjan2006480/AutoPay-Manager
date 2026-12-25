package com.autopaymanager.repository;

import com.autopaymanager.entity.FreeTrial;
import com.autopaymanager.entity.TrialStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FreeTrialRepository extends JpaRepository<FreeTrial, Long> {

    @Override
    @EntityGraph(attributePaths = {"user", "convertedAutopay"})
    Optional<FreeTrial> findById(Long id);

    @EntityGraph(attributePaths = {"user", "convertedAutopay"})
    List<FreeTrial> findByUserIdOrderByTrialExpiryDateAscIdDesc(Long userId);

    @EntityGraph(attributePaths = {"user", "convertedAutopay"})
    List<FreeTrial> findByUserIdAndStatusOrderByTrialExpiryDateAsc(Long userId, TrialStatus status);

    @EntityGraph(attributePaths = {"user", "convertedAutopay"})
    List<FreeTrial> findByStatusAndTrialExpiryDateLessThanEqual(TrialStatus status, LocalDate date);
}
