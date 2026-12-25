package com.autopaymanager.repository;

import com.autopaymanager.entity.GmailSyncHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GmailSyncHistoryRepository extends JpaRepository<GmailSyncHistory, Long> {

    List<GmailSyncHistory> findTop20ByUserIdOrderByStartedAtDescIdDesc(Long userId);

    void deleteByUserId(Long userId);
}
