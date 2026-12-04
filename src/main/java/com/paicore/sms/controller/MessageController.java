package com.paicore.sms.controller;

import com.paicore.sms.dto.SendMessageRequest;
import com.paicore.sms.dto.SendMessageResponse;
import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.repository.CdrRepository;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/messages")
public class MessageController {
    private static final Logger log = LoggerFactory.getLogger(MessageController.class);

    private final CdrRepository cdrRepository;

    public MessageController(CdrRepository cdrRepository) {
        this.cdrRepository = cdrRepository;
    }

    @PostMapping
    public ResponseEntity<SendMessageResponse> send(@Valid @RequestBody SendMessageRequest request) {
        UUID messageId = UUID.randomUUID();
        UUID cdrId = UUID.randomUUID();
        Instant startedAt = Instant.now();

        CdrEntity cdr = new CdrEntity(
                cdrId,
                messageId,
                request.sourceAddress(),
                request.destinationAddress(),
                request.message(),
                CdrStatus.PENDING,
                startedAt
        );

        log.info("About to save CDR cdrId={} messageId={}", cdrId, messageId);
        CdrEntity saved = cdrRepository.saveAndFlush(cdr);
        log.info("Saved CDR cdrId={} persistedStatus={}", saved.getCdrId(), saved.getStatus());

        log.info("Accepted message messageId={} cdrId={} destination={}",
                messageId, cdrId, request.destinationAddress());

        return ResponseEntity.accepted().body(new SendMessageResponse(messageId));
    }
}
