package com.paicore.sms.controller;

import com.paicore.sms.dto.SendMessageRequest;
import com.paicore.sms.dto.SendMessageResponse;
import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.repository.CdrRepository;
import com.paicore.sms.service.MessageSubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Messages", description = "SMS submission endpoints")
public class MessageController {
    private static final Logger log = LoggerFactory.getLogger(MessageController.class);

    private final MessageSubmissionService messageSubmissionService;

    public MessageController(MessageSubmissionService messageSubmissionService) {
        this.messageSubmissionService = messageSubmissionService;
    }

    @Operation(
            summary = "Submit an SMS for asynchronous delivery",
            description = "Validates the request, persists a PENDING CDR, and return 202"
                + "with a messageId. The SMPP submission happens asynchronously on a "
                + "virtual thread; the final status (SUBMITTED/FAILED) is available via "
                + "GET /api/v1/cdrs.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Request accepted",
            content = @Content(schema = @Schema(implementation = SendMessageResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation failed (RFC 9457)",
            content = @Content(mediaType = "application/problem+json"))
    })
    @PostMapping
    public ResponseEntity<SendMessageResponse> send(@Valid @RequestBody SendMessageRequest request) {
        SendMessageResponse response = messageSubmissionService.submit(request);
        return ResponseEntity.accepted().body(response);
    }
}
