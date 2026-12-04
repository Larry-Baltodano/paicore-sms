package com.paicore.sms.dto;

import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;

import java.time.Instant;
import java.util.UUID;

public record CdrResponse(
        UUID cdrId,
        UUID messageId,
        String smppMessageId,
        String sourceAddress,
        String destinationAddress,
        CdrStatus status,
        Integer commandStatus,
        String errorMessage,
        Instant startedAt,
        Instant completedAt,
        Long processingTimeMs
) {
    public static CdrResponse from (CdrEntity e) {
        return new CdrResponse(
                e.getCdrId(),
                e.getMessageId(),
                e.getSmppMessageId(),
                e.getSourceAddress(),
                e.getDestinationAddress(),
                e.getStatus(),
                e.getCommandStatus(),
                e.getErrorMessage(),
                e.getStartedAt(),
                e.getCompletedAt(),
                e.getProcessingTimeMs()
        );
    }
}
