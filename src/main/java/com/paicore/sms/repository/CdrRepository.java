package com.paicore.sms.repository;

import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CdrRepository extends JpaRepository<CdrEntity, UUID> {
    Optional<CdrEntity> findByMessageId(UUID messageId);

    /**
     * Query with all optional filters. Spring Data JPA derives the query from the method name.
     * Nulls mean "no filter"
     */
    Page<CdrEntity> findByStartedAtGreaterThanEqualAndStartedAtLessThanAndMessageIdAndStatus(
            Instant from,
            Instant to,
            UUID messageId,
            CdrStatus status,
            Pageable pageable
    );

    @Query("""
        SELECT c FROM CdrEntity c
        WHERE c.startedAt >= :from
            AND c.startedAt < :to
            AND (:messageId IS NULL OR c.messageId = :messageId)
            AND (:status IS NULL OR c.status = :status)
        """)
    Page<CdrEntity> search(
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("messageId") UUID messageId,
            @Param("status") CdrStatus status,
            Pageable pageable
    );
}
