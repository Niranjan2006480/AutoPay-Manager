package com.autopaymanager.repository;

import com.autopaymanager.entity.GmailProcessedMessage;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GmailProcessedMessageRepository extends JpaRepository<GmailProcessedMessage, Long> {

    boolean existsByGmailConnectionIdAndGmailMessageId(Long gmailConnectionId, String gmailMessageId);

    Optional<GmailProcessedMessage> findByGmailConnectionIdAndGmailMessageId(Long gmailConnectionId, String gmailMessageId);

    void deleteByUserId(Long userId);
}
