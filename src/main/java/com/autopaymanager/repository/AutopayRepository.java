package com.autopaymanager.repository;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the 'autopays' table.
 * Uses @EntityGraph on queries so lazy 'user' ownership checks never trigger extra N+1 selects
 * or LazyInitializationException when open-in-view is disabled.
 */
@Repository
public interface AutopayRepository extends JpaRepository<Autopay, Long> {

    @Override
    @EntityGraph(attributePaths = {"user"})
    Optional<Autopay> findById(Long id);

    @EntityGraph(attributePaths = {"user"})
    List<Autopay> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<Autopay> findByUser(User user);

    @EntityGraph(attributePaths = {"user"})
    List<Autopay> findByUserIdAndStatus(Long userId, AutopayStatus status);

    @EntityGraph(attributePaths = {"user"})
    List<Autopay> findByUserAndStatus(User user, AutopayStatus status);

    @EntityGraph(attributePaths = {"user"})
    List<Autopay> findByStatus(AutopayStatus status);
}
