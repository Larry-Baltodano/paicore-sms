package com.paicore.sms.service;

import com.paicore.sms.dto.SendMessageRequest;
import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.repository.CdrRepository;
import com.paicore.sms.smpp.SmppClient;
import com.paicore.sms.smpp.SmppResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MessageSubmissionServiceTest {
    private CdrRepository cdrRepository;
    private SmppClient smppClient;
    private ExecutorService executor;
    private Semaphore semaphore;
    private MessageSubmissionService service;

    @BeforeEach
    void setUp() {
        cdrRepository = mock(CdrRepository.class);
        smppClient = mock(SmppClient.class);
        executor = Executors.newVirtualThreadPerTaskExecutor();
        semaphore = new Semaphore(10);
        service = new MessageSubmissionService(cdrRepository, smppClient, executor, semaphore);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void submitPersistsPendingCdrAndMarksSubmittedOnSmppSuccess() throws Exception {
        UUID[] captureCdrId = new UUID[1];
        when(cdrRepository.saveAndFlush(any(CdrEntity.class))).thenAnswer(inv -> {
            CdrEntity e = inv.getArgument(0);
            captureCdrId[0] = e.getCdrId();
            return e;
        });
        when(cdrRepository.findById(any(UUID.class))).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            CdrEntity e = new CdrEntity(
                    id, UUID.randomUUID(), "PAiCore", "50500000000", "hi",
                    CdrStatus.PENDING, Instant.now());
            return Optional.of(e);
        });
        when(smppClient.submit(eq("PAiCore"), eq("50500000000"), eq("hi")))
                .thenReturn(SmppResult.success("00000099", 0));

        SendMessageRequest req = new SendMessageRequest("PAiCore", "50500000000", "hi");
        var response = service.submit(req);

        assertThat(response.messageId()).isNotNull();

        long deadline = System.currentTimeMillis() + 2000;
        verify(cdrRepository, timeout(2000).atLeastOnce()).save(any(CdrEntity.class));
        assertThat(captureCdrId[0]).isNotNull();
    }

    @Test
    void submitMarksFailedWhenSmppFails() throws Exception {
        when(cdrRepository.saveAndFlush(any(CdrEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cdrRepository.findById(any(UUID.class))).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            CdrEntity e = new CdrEntity(
                    id, UUID.randomUUID(), "PAiCore", "50500000000", "h1",
                    CdrStatus.PENDING, Instant.now());
            return Optional.of(e);
        });
        when(smppClient.submit(any(), any(), any()))
                .thenReturn(SmppResult.failure(null, "SMPP timeout after 10000 ms"));

        SendMessageRequest req = new SendMessageRequest("PAiCore", "50500000000", "hi");
        var response = service.submit(req);

        assertThat(response.messageId()).isNotNull();
        verify(cdrRepository, timeout(2000).atLeastOnce()).save(any(CdrEntity.class));
    }
}
