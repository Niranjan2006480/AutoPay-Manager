package com.autopaymanager.repository;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the 'reminders' table.
 * Fetches linked autopay data eagerly per query using @EntityGraph so DTO conversion is safe.
 */
@Repository
public interface ReminderRepository extends JpaRepository<Reminder, Long> {

    @Override
    @EntityGraph(attributePaths = {"autopay", "autopay.user"})
    Optional<Reminder> findById(Long id);

    @EntityGraph(attributePaths = {"autopay"})
    List<Reminder> findByAutopayIdOrderByReminderDateAsc(Long autopayId);

    @EntityGraph(attributePaths = {"autopay"})
    List<Reminder> findByAutopayOrderByReminderDateAsc(Autopay autopay);

    @EntityGraph(attributePaths = {"autopay"})
    List<Reminder> findByReminderDateAndReminderStatus(LocalDate reminderDate, ReminderStatus reminderStatus);

    /**
     * Retrieves reminders whose reminderDate is on or before the given date,
     * with the specified status, ordered by reminderDate ascending.
     */
    @EntityGraph(attributePaths = {"autopay"})
    List<Reminder> findByReminderDateLessThanEqualAndReminderStatusOrderByReminderDateAsc(
            LocalDate reminderDate, ReminderStatus reminderStatus);

    /**
     * Retrieves all reminders belonging to a particular user via their autopays,
     * ordered by reminderDate ascending.
     */
    @EntityGraph(attributePaths = {"autopay"})
    List<Reminder> findByAutopayUserIdOrderByReminderDateAsc(Long userId);

    /**
     * Counts reminders with a given status for a user directly in MySQL without loading full rows.
     */
    long countByAutopayUserIdAndReminderStatus(Long userId, ReminderStatus reminderStatus);

    boolean existsByDedupeKey(String dedupeKey);

    @EntityGraph(attributePaths = {"autopay", "autopay.user"})
    List<Reminder> findByReminderStatusAndSnoozedUntilLessThanEqual(ReminderStatus status, LocalDate date);
}
