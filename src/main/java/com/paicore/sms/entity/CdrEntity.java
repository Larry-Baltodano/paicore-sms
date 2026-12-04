package com.paicore.sms.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cdr")
public class CdrEntity {
    @Id
    @Column(name = "cdr_id", nullable = false, updatable = false)
    private UUID cdrId;

    @Column(name = "message_id", nullable = false, unique = true, updatable = false)
    private UUID messageId;

    @Column(name = "smpp_message_id", length = 255)
    private String smppMessageId;

    @Column(name = "source_address", nullable = false, length = 20)
    private String sourceAddress;

    @Column(name = "destination_address", nullable = false, length = 20)
    private String destinationAddress;

    @Column(name = "message_text", nullable = false, length = 160)
    private String messageText;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CdrStatus status;

    @Column(name = "command_status")
    private Integer commandStatus;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "processing_time_ms")
    private Long processingTimeMs;

    protected CdrEntity() {}

    public CdrEntity(UUID cdrId, UUID messageId, String sourceAddress, String destinationAddress, String messageText,
                     CdrStatus status, Instant startedAt) {
        this.cdrId = cdrId;
        this.messageId = messageId;
        this.sourceAddress = sourceAddress;
        this.destinationAddress = destinationAddress;
        this.messageText = messageText;
        this.status = status;
        this.startedAt = startedAt;
    }

    public UUID getCdrId() {
        return cdrId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public String getSmppMessageId() {
        return smppMessageId;
    }

    public String getSourceAddress() {
        return sourceAddress;
    }

    public String getDestinationAddress() {
        return destinationAddress;
    }

    public String getMessageText() {
        return messageText;
    }

    public CdrStatus getStatus() {
        return status;
    }

    public Integer getCommandStatus() {
        return commandStatus;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Long getProcessingTimeMs() {
        return processingTimeMs;
    }

    public void markSubmitted(String smppMessageId, int commandStatus, Instant completeAt) {
        this.smppMessageId = smppMessageId;
        this.commandStatus = commandStatus;
        this.status = CdrStatus.SUBMITTED;
        this.completedAt = completeAt;
        this.processingTimeMs = completeAt.toEpochMilli() - startedAt.toEpochMilli();
    }

    public void markFailed(Integer commandStatus, String errorMessage, Instant completedAt) {
        this.commandStatus = commandStatus;
        this.errorMessage = errorMessage;
        this.status = CdrStatus.FAILED;
        this.completedAt = completedAt;
        this.processingTimeMs = completedAt.toEpochMilli() - startedAt.toEpochMilli();
    }
}
