package com.paicore.sms.service;

import com.paicore.sms.dto.CdrResponse;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.repository.CdrRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class CdrQueryService {
    private final CdrRepository cdrRepository;

    public CdrQueryService(CdrRepository cdrRepository) {
        this.cdrRepository = cdrRepository;
    }

    @Transactional(readOnly = true)
    public Page<CdrResponse> search(Instant from, Instant to,
                                    UUID messageId, CdrStatus status,
                                    Pageable pageable) {
        return cdrRepository.search(from, to, messageId, status, pageable)
                .map(CdrResponse::from);
    }
}
