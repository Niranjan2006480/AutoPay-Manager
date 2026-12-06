package com.autopaymanager.repository;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.PaymentTransaction;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the 'payment_transactions' table.
 * Loads related autopay and owner user in the same query using @EntityGraph to avoid lazy errors.
 */
@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    @Override
    @EntityGraph(attributePaths = {"autopay", "autopay.user"})
    Optional<PaymentTransaction> findById(Long id);

    @EntityGraph(attributePaths = {"autopay", "autopay.user"})
    List<PaymentTransaction> findByAutopayIdOrderByTransactionDateDesc(Long autopayId);

    @EntityGraph(attributePaths = {"autopay", "autopay.user"})
    List<PaymentTransaction> findByAutopayOrderByTransactionDateDesc(Autopay autopay);

    // Fetch all payment transactions across every autopay owned by a user, newest first.
    @EntityGraph(attributePaths = {"autopay", "autopay.user"})
    List<PaymentTransaction> findByAutopayUserIdOrderByTransactionDateDescIdDesc(Long userId);
}
