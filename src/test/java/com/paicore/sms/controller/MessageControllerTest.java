package com.paicore.sms.controller;

import com.paicore.sms.entity.CdrEntity;
import com.paicore.sms.repository.CdrRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MessageController.class)
class MessageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CdrRepository cdrRepository;

    @Test
    void validRequestReturns202AndMessageId() throws Exception {
        when(cdrRepository.saveAndFlush(any(CdrEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        String body = """
                {"sourceAddress":"PAiCore","destinationAddress":"50500000000","message":"Hello"}
                """;
        mockMvc.perform(post("/api/v1/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.messageId").isNotEmpty());
    }

    @Test
    void invalidRequestReturns400WithFieldErrors() throws Exception {
        String body = """
                {"sourceAddress":"","destinationAddress":"+123","message":""}
                """;
        mockMvc.perform(post("/api/v1/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.sourceAddress").exists())
                .andExpect(jsonPath("$.errors.destinationAddress").exists())
                .andExpect(jsonPath("$.errors.message").exists());
    }
}