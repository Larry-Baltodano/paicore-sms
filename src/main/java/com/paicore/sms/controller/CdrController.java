package com.paicore.sms.controller;

import com.paicore.sms.dto.CdrResponse;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.service.CdrQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cdrs")
public class CdrController {
    private final CdrQueryService cdrQueryService;

    public CdrController(CdrQueryService cdrQueryService) {
        this.cdrQueryService = cdrQueryService;
    }

    @GetMapping
    public ResponseEntity<Page<CdrResponse>> list(
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)Instant from,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)Instant to,
            @RequestParam(required = false) UUID messageId,
            @RequestParam(required = false) CdrStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
            ) {
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("'from' must be before 'to'");
        }
        if (status == CdrStatus.PENDING) {
            throw new IllegalArgumentException("'status' filter only accepts SUBMITTED or FAILED");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startedAt"));
        Page<CdrResponse> result = cdrQueryService.search(from, to, messageId, status, pageable);
        return ResponseEntity.ok(result);
    }
}
