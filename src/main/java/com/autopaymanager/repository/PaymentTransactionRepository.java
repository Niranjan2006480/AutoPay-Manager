package com.autopaymanager.repository;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.PaymentTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    List<PaymentTransaction> findByAutopayIdOrderByTransactionDateDesc(Long autopayId);

    List<PaymentTransaction> findByAutopayOrderByTransactionDateDesc(Autopay autopay);
}
