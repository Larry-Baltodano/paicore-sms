package com.paicore.sms.controller;

import com.paicore.sms.dto.CdrResponse;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.service.CdrQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "CDRs", description = "Call Detail Record query endpoints")
public class CdrController {
    private final CdrQueryService cdrQueryService;

    public CdrController(CdrQueryService cdrQueryService) {
        this.cdrQueryService = cdrQueryService;
    }

    @Operation(
            summary = "Query CDRs by date range with optional filters",
            description = "Returns a paginated list of CDRs. `from` is inclusive, `to` is "
                + "exclusive, both ISO-8601 UTC. `status` only accepts SUBMITTED or FAILED."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of CDRs"),
            @ApiResponse(responseCode = "400", description = "Invalid parameters (RFC 9457)",
            content = @io.swagger.v3.oas.annotations.media.Content(mediaType = "application/problem+json"))
    })
    @GetMapping
    public ResponseEntity<Page<CdrResponse>> list(
            @Parameter(description = "Start of range, inclusive", required = true)
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)Instant from,
            @Parameter(description = "End of range, exclusive", required = true)
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)Instant to,
            @Parameter(description = "Filter by message UUID")
            @RequestParam(required = false) UUID messageId,
            @Parameter(description = "Filter by status (SUBMITTED or FAILED)")
            @RequestParam(required = false) CdrStatus status,
            @Parameter(description = "Zero-based page number")
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "Page size (default 20, max 100)")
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
