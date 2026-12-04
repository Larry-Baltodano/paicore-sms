package com.paicore.sms.service;

import com.paicore.sms.dto.SendMessageRequest;
import com.paicore.sms.dto.SendMessageResponse;
import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.repository.CdrRepository;
import com.paicore.sms.smpp.SmppClient;
import com.paicore.sms.smpp.SmppResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;

@Service
public class MessageSubmissionService {
    private static final Logger log = LoggerFactory.getLogger(MessageSubmissionService.class);

    private final CdrRepository cdrRepository;
    private final SmppClient smppClient;
    private final ExecutorService submissionExecutor;
    private final Semaphore submissionSemaphore;

    public MessageSubmissionService(CdrRepository cdrRepository, SmppClient smppClient,
                                    ExecutorService submissionExecutor, Semaphore submissionSemaphore) {
        this.cdrRepository = cdrRepository;
        this.smppClient = smppClient;
        this.submissionExecutor = submissionExecutor;
        this.submissionSemaphore = submissionSemaphore;
    }

    /**
     * Persists a PENDING CDR synchronously, then hands off the SMPP submission
     * to virtual thread. Returns immediately with the generated messageId.
     * If the CDR cannot be persisted, throws (the controller will return 500
     * and no 202 is sent - no request is accepted without a traceable CDR).
     */
    public SendMessageResponse submit(SendMessageRequest request) {
        UUID messsageId = UUID.randomUUID();
        UUID cdrId = UUID.randomUUID();
        Instant startedAt = Instant.now();

        CdrEntity cdr = new CdrEntity(
                cdrId,
                messsageId,
                request.sourceAddress(),
                request.destinationAddress(),
                request.message(),
                CdrStatus.PENDING,
                startedAt
        );
        cdrRepository.saveAndFlush(cdr);
        log.info("Accepted message messageId={} cdrId={} destination={}",
                messsageId, cdrId, request.destinationAddress());

        try {
            submissionExecutor.submit(() -> proccessSubmission(cdrId, messsageId, request, startedAt));
        } catch (RejectedExecutionException e) {
            log.error("Submission rejected by executor (shutting down?) messageId={}", messsageId, e);
            markFailed(cdrId, null, "Submission rejected: executor is shutting down", Instant.now());
            throw e;
        }

        return new SendMessageResponse(messsageId);
    }

    /**
     * Runs on a virtual thread. Acquires a semaphore permit (limits concurrent
     * submissions), performs the SMPP submit (which is serialized by the
     * SmppClient's ReentrantLock), then updates the CDR to SUBMITTED or FAILED.
     */
    private void proccessSubmission(UUID cdrId, UUID messageId, SendMessageRequest request, Instant startedAt) {
        boolean acquired = false;
        try {
            submissionSemaphore.acquire();
            acquired = true;
            log.debug("Processing submission messageId={} cdrId={}", messageId, cdrId);

            SmppResult result = smppClient.submit(
                    request.sourceAddress(),
                    request.destinationAddress(),
                    request.message()
            );

            Instant completedAt = Instant.now();
            if (result.success()) {
                markSubmitted(cdrId, result.smppMessageId(), result.commandStatus(), completedAt);
                log.info("CDR SUBMITTED messageId={} cdrId={} smppMessageId={} durationMs={}",
                        messageId, cdrId, result.smppMessageId(), completedAt.toEpochMilli() - startedAt.toEpochMilli());
            } else {
                markFailed(cdrId, result.commandStatus(), result.errorMessage(), completedAt);
                log.warn("CDR FAILED messageId={} cdrId={} error={} durationMs={}",
                        messageId, cdrId, result.errorMessage(), completedAt.toEpochMilli() - startedAt.toEpochMilli());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            markFailed(cdrId, null, "Interrupted during processing (app shutting down)", Instant.now());
            log.warn("Submission interrupted messageId={} cdrId={}", messageId, cdrId);
        } catch (Exception e) {
            markFailed(cdrId, null, "Unexpected error: " + e.getMessage(), Instant.now());
            log.error("Unexpected error in submission messageId={} cdrId={}", messageId, cdrId, e);
        } finally {
            if (acquired) {
                submissionSemaphore.release();
            }
        }
    }

    protected void markSubmitted(UUID cdrId, String smppMessageId, Integer commandStatus, Instant completedAt) {
        cdrRepository.findById(cdrId).ifPresentOrElse(cdr -> {
            cdr.markSubmitted(smppMessageId, commandStatus == null ? 0 : commandStatus, completedAt);
            cdrRepository.save(cdr);
        }, () -> log.error("CDR not found for markSubmitted cdrId={}", cdrId));
    }

    protected void markFailed(UUID cdrId, Integer commandStatus, String errorMessage, Instant completedAt) {
        cdrRepository.findById(cdrId).ifPresentOrElse(cdr -> {
            cdr.markFailed(commandStatus, errorMessage, completedAt);
            cdrRepository.save(cdr);
        }, () -> log.error("CDR not found for markFailed cdrId={}", cdrId));
    }
}
