package com.autopaymanager.repository;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AutopayRepository extends JpaRepository<Autopay, Long> {

    List<Autopay> findByUserId(Long userId);

    List<Autopay> findByUser(User user);

    List<Autopay> findByUserIdAndStatus(Long userId, AutopayStatus status);

    List<Autopay> findByUserAndStatus(User user, AutopayStatus status);
}
