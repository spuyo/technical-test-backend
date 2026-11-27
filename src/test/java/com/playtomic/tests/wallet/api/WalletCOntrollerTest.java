package com.playtomic.tests.wallet.api;

import com.playtomic.tests.wallet.api.dto.WalletResponse;
import com.playtomic.tests.wallet.domain.WalletStatus;
import com.playtomic.tests.wallet.service.WalletNotFoundException;
import com.playtomic.tests.wallet.service.WalletQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {WalletController.class, GlobalExceptionHandler.class})
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WalletQueryService walletQueryService;

    @Test
    void shouldReturnWalletWhenExists() throws Exception {
        UUID walletId = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-27T08:00:00Z");

        when(walletQueryService.getWallet(walletId)).thenReturn(
                new WalletResponse(walletId, new BigDecimal("50.00"), "EUR", WalletStatus.ACTIVE, now, now)
        );

        mockMvc.perform(get("/wallets/{walletId}", walletId))
                .andExpect(status().isOk())
                .andExpect(contentTypeIsJson())
                .andExpect(jsonPath("$.id").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(50.00))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldReturn404WhenWalletDoesNotExist() throws Exception {
        UUID walletId = UUID.randomUUID();
        when(walletQueryService.getWallet(walletId)).thenThrow(new WalletNotFoundException(walletId));

        mockMvc.perform(get("/wallets/{walletId}", walletId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Wallet Not Found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturn400WhenWalletIdIsNotValidUuid() throws Exception {
        mockMvc.perform(get("/wallets/{walletId}", "invalid-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.status").value(400));
    }

    private static org.springframework.test.web.servlet.ResultMatcher contentTypeIsJson() {
        return result -> {
            String ct = result.getResponse().getContentType();
            if (ct == null || (!ct.contains(MediaType.APPLICATION_JSON_VALUE) && !ct.contains("application/problem+json"))) {
                throw new AssertionError("Unexpected content type: " + ct);
            }
        };
    }
}