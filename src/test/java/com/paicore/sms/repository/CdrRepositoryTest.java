package com.paicore.sms.repository;

import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CdrRepositoryTest {
    @Autowired
    private CdrRepository cdrRepository;

    @Test
    void searchFiltersByDateRangeStatusAndMessageId() {
        Instant base = Instant.parse("2026-12-01T10:00:00Z");
        CdrEntity submitted = new CdrEntity(UUID.randomUUID(), UUID.randomUUID(),
                "PAiCore", "50500000000", "hi", CdrStatus.PENDING, base);
        submitted.markSubmitted("00000001", 0, base.plusSeconds(1));
        cdrRepository.save(submitted);

        CdrEntity failed = new CdrEntity(UUID.randomUUID(), UUID.randomUUID(),
                "PAiCore", "50500000001", "hi", CdrStatus.PENDING, base.plusSeconds(10));
        failed.markFailed(1, "boom", base.plusSeconds(11));
        cdrRepository.save(failed);

        CdrEntity outsideRange = new CdrEntity(UUID.randomUUID(), UUID.randomUUID(),
                "PAiCore", "50500000002", "hi", CdrStatus.PENDING,
                Instant.parse("2026-11-01T10:00:00Z"));
        outsideRange.markSubmitted("00000002", 0, outsideRange.getStartedAt().plusSeconds(1));
        cdrRepository.save(outsideRange);

        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "startedAt"));

        Page<CdrEntity> all = cdrRepository.search(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                null, null, pageable);
        assertThat(all.getTotalElements()).isEqualTo(2);

        Page<CdrEntity> submittedPage = cdrRepository.search(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                null, CdrStatus.SUBMITTED, pageable);
        assertThat(submittedPage.getTotalElements()).isEqualTo(1);

        Page<CdrEntity> failedPage = cdrRepository.search(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                null, CdrStatus.FAILED, pageable);
        assertThat(failedPage.getTotalElements()).isEqualTo(1);

        Page<CdrEntity> byMessage = cdrRepository.search(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                submitted.getMessageId(), null, pageable);
        assertThat(byMessage.getTotalElements()).isEqualTo(1);
    }

    @Test
    void searchRespectsPaginationAndOrdering() {
        Instant base = Instant.parse("2026-12-01T10:00:00Z");
        for (int i = 0; i < 5; i++) {
            CdrEntity e = new CdrEntity(UUID.randomUUID(), UUID.randomUUID(),
                    "PAiCore", "5050000000" + i, "hi", CdrStatus.PENDING,
                    base.plusSeconds(i));
            e.markSubmitted("0000000" + i, 0, e.getStartedAt().plusSeconds(1));
            cdrRepository.save(e);
        }

        Page<CdrEntity> firstPage = cdrRepository.search(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                null, null,
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "startedAt")));
        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getTotalPages()).isEqualTo(3);
        assertThat(firstPage.getContent().get(0).getStartedAt())
                .isAfterOrEqualTo(firstPage.getContent().get(1).getStartedAt());
    }
}
