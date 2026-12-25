package com.autopaymanager.repository;

import com.autopaymanager.entity.GmailConnection;
import com.autopaymanager.entity.GmailConnectionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GmailConnectionRepository extends JpaRepository<GmailConnection, Long> {

    @EntityGraph(attributePaths = {"user"})
    Optional<GmailConnection> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<GmailConnection> findByConnectionStatus(GmailConnectionStatus status);
}
