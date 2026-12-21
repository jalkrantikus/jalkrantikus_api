package com.jalkrantikus.api.pump.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.jalkrantikus.api.pump.model.CommandStatus;
import com.jalkrantikus.api.pump.model.PumpCommand;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Status changes are conditional single-statement updates rather than load-modify-save, because the API thread
 * (sending), the MQTT thread (acks) and the expiry job can touch the same command at the same moment;
 * each update only applies from the states it is allowed to leave, so none overwrites another's result.
 */
public interface PumpCommandRepository extends JpaRepository<PumpCommand, String> {
    Optional<PumpCommand> findByIdAndPumpDeviceId(String id, String pumpDeviceId);

    List<PumpCommand> findByPumpDeviceIdOrderByCreatedAtDesc(String pumpDeviceId, Pageable page);

    long countByPumpDeviceIdAndCreatedAtAfter(String pumpDeviceId, Instant after);

    /** Records when the broker accepted the command, and moves it PENDING → SENT unless an ack got there first. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update PumpCommand c set c.sentAt = :now, c.status = case when c.status = :pending then :sent else c.status end "
            + "where c.id = :id")
    int markSent(@Param("id") String id, @Param("now") Instant now,
                 @Param("pending") CommandStatus pending, @Param("sent") CommandStatus sent);

    /** Changes the status of one pump's command only if it is currently in one of {@code from}. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update PumpCommand c set c.status = :to, c.ackedAt = coalesce(c.ackedAt, :ackedAt), "
            + "c.completedAt = :completedAt, c.resultMessage = coalesce(:message, c.resultMessage) "
            + "where c.id = :id and c.pumpDeviceId = :pumpDeviceId and c.status in :from")
    int transition(@Param("id") String id, @Param("pumpDeviceId") String pumpDeviceId,
                   @Param("from") Collection<CommandStatus> from, @Param("to") CommandStatus to,
                   @Param("ackedAt") Instant ackedAt, @Param("completedAt") Instant completedAt,
                   @Param("message") String message);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update PumpCommand c set c.status = :expired, c.completedAt = :now "
            + "where c.status in :open and c.expiresAt < :now")
    int expireOpen(@Param("now") Instant now, @Param("open") Collection<CommandStatus> open,
                   @Param("expired") CommandStatus expired);
}
