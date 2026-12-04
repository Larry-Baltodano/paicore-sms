package com.paicore.sms.controller;

import com.paicore.sms.dto.SendMessageRequest;
import com.paicore.sms.dto.SendMessageResponse;
import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.repository.CdrRepository;
import com.paicore.sms.service.MessageSubmissionService;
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

    private final MessageSubmissionService messageSubmissionService;

    public MessageController(MessageSubmissionService messageSubmissionService) {
        this.messageSubmissionService = messageSubmissionService;
    }

    @PostMapping
    public ResponseEntity<SendMessageResponse> send(@Valid @RequestBody SendMessageRequest request) {
        SendMessageResponse response = messageSubmissionService.submit(request);
        return ResponseEntity.accepted().body(response);
    }
}
