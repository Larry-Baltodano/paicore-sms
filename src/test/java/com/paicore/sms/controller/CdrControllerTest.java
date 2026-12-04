package com.paicore.sms.controller;

import com.paicore.sms.dto.CdrResponse;
import com.paicore.sms.entity.CdrStatus;
import com.paicore.sms.service.CdrQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CdrController.class)
class CdrControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CdrQueryService cdrQueryService;

    @Test
    void validQueryReturns200WithPage() throws Exception {
        CdrResponse cdr = new CdrResponse(
                UUID.randomUUID(), UUID.randomUUID(), "00000001",
                "PAiCore", "50500000000", CdrStatus.SUBMITTED, 0, null,
                Instant.parse("2026-12-01T10:00:00Z"),
                Instant.parse("2026-12-01T10:00:01Z"), 1000L
        );
        Page<CdrResponse> page = new PageImpl<>(List.of(cdr));
        when(cdrQueryService.search(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/cdrs")
                        .param("from", "2026-12-01T00:00:00Z")
                        .param("to", "2026-12-02T00:00:00Z")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.content[0].smppMessageId").value("00000001"));
    }

    @Test
    void fromAfterToReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/cdrs")
                        .param("from", "2026-12-02T00:00:00Z")
                        .param("to", "2026-12-01T00:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void statusPendingReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/cdrs")
                        .param("from", "2026-12-01T00:00:00Z")
                        .param("to", "2026-12-02T00:00:00Z")
                        .param("status", "PENDING"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void sizeOver100Returns400() throws Exception {
        mockMvc.perform(get("/api/v1/cdrs")
                        .param("from", "2026-12-01T00:00:00Z")
                        .param("to", "2026-12-02T00:00:00Z")
                        .param("size", "500"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingFromReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/cdrs")
                        .param("to", "2026-12-02T00:00:00Z"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidFromFormatReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/cdrs")
                        .param("from", "not-a-date")
                        .param("to", "2026-12-02T00:00:00Z"))
                .andExpect(status().isBadRequest());
    }
}
