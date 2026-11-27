package com.playtomic.tests.wallet.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.playtomic.tests.wallet.api.dto.TopUpRequest;
import com.playtomic.tests.wallet.api.dto.TopUpResponse;
import com.playtomic.tests.wallet.api.dto.WalletResponse;
import com.playtomic.tests.wallet.domain.WalletStatus;
import com.playtomic.tests.wallet.service.WalletNotFoundException;
import com.playtomic.tests.wallet.service.WalletQueryService;
import com.playtomic.tests.wallet.service.WalletTopUpService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WalletController.class)
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private WalletQueryService walletQueryService;

    @MockBean
    private WalletTopUpService walletTopUpService;

    @Test
    void shouldReturnWalletWhenExists() throws Exception {
        UUID walletId = UUID.randomUUID();
        WalletResponse response = new WalletResponse(
                walletId,
                new BigDecimal("100.00"),
                "EUR",
                WalletStatus.ACTIVE,
                Instant.now(),
                Instant.now()
        );

        when(walletQueryService.getWallet(walletId)).thenReturn(response);

        mockMvc.perform(get("/wallets/{walletId}", walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(100.00));
    }

    @Test
    void shouldReturn400WhenWalletIdIsNotValidUuid() throws Exception {
        mockMvc.perform(get("/wallets/{walletId}", "not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404WhenWalletDoesNotExist() throws Exception {
        UUID walletId = UUID.randomUUID();
        when(walletQueryService.getWallet(walletId)).thenThrow(new WalletNotFoundException(walletId));

        mockMvc.perform(get("/wallets/{walletId}", walletId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn201OnValidTopUp() throws Exception {
        UUID walletId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        String idempotencyKey = "idem-001";
        TopUpRequest request = new TopUpRequest("4111222233334444", new BigDecimal("30.00"));
        TopUpResponse response = new TopUpResponse(
                txId,
                walletId,
                new BigDecimal("30.00"),
                new BigDecimal("80.00"),
                idempotencyKey,
                Instant.now()
        );

        when(walletTopUpService.topUp(eq(walletId), eq(idempotencyKey), any(TopUpRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/wallets/{walletId}/top-ups", walletId)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionId").value(txId.toString()))
                .andExpect(jsonPath("$.balance").value(80.00))
                .andExpect(jsonPath("$.idempotencyKey").value(idempotencyKey));
    }

    @Test
    void shouldReturn400WhenIdempotencyKeyHeaderIsMissing() throws Exception {
        UUID walletId = UUID.randomUUID();
        TopUpRequest request = new TopUpRequest("4111222233334444", new BigDecimal("30.00"));

        mockMvc.perform(post("/wallets/{walletId}/top-ups", walletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenTopUpAmountIsBelowMinimum() throws Exception {
        UUID walletId = UUID.randomUUID();
        String invalidJson = """
                {
                  "creditCardNumber": "4111222233334444",
                  "amount": 0.00
                }
                """;

        mockMvc.perform(post("/wallets/{walletId}/top-ups", walletId)
                        .header("Idempotency-Key", "idem-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn409OnOptimisticLockConflict() throws Exception {
        UUID walletId = UUID.randomUUID();
        TopUpRequest request = new TopUpRequest("4111222233334444", new BigDecimal("30.00"));

        when(walletTopUpService.topUp(eq(walletId), eq("idem-003"), any(TopUpRequest.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException("Wallet", walletId));

        mockMvc.perform(post("/wallets/{walletId}/top-ups", walletId)
                        .header("Idempotency-Key", "idem-003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }
}