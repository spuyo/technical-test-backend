package com.playtomic.tests.wallet.service;

import com.playtomic.tests.wallet.api.dto.TopUpRequest;
import com.playtomic.tests.wallet.api.dto.TopUpResponse;
import com.playtomic.tests.wallet.domain.TransactionStatus;
import com.playtomic.tests.wallet.domain.TransactionType;
import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.domain.WalletTransaction;
import com.playtomic.tests.wallet.repository.WalletRepository;
import com.playtomic.tests.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class WalletTopUpIntegrationTest {

    @Autowired
    private WalletTopUpService walletTopUpService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @MockBean
    private StripeService stripeService;

    @BeforeEach
    void cleanDatabase() {
        walletTransactionRepository.deleteAll();
        walletRepository.deleteAll();
    }

    @Test
    void shouldTopUpWalletAndRemainIdempotentOnRetry() {
        // Arrange
        Wallet wallet = walletRepository.save(
                new Wallet("EUR", new BigDecimal("50.00"))
        );
        String idempotencyKey = "idem-" + UUID.randomUUID();
        String cardNumber = "4111222233334444";
        BigDecimal topUpAmount = new BigDecimal("25.00");
        TopUpRequest request = new TopUpRequest(cardNumber, topUpAmount);

        when(stripeService.charge(eq(cardNumber), eq(topUpAmount)))
                .thenReturn(new Payment("pay_12345"));

        // Act: first call and retry with same Idempotency-Key
        TopUpResponse firstResponse = walletTopUpService.topUp(wallet.getId(), idempotencyKey, request);
        TopUpResponse secondResponse = walletTopUpService.topUp(wallet.getId(), idempotencyKey, request);

        // Assert: balance updated once, Stripe charged once, and same transaction returned
        Wallet updatedWallet = walletRepository.findById(wallet.getId()).orElseThrow();
        assertThat(updatedWallet.getBalance()).isEqualByComparingTo("75.00");
        assertThat(secondResponse.transactionId()).isEqualTo(firstResponse.transactionId());
        assertThat(secondResponse.balance()).isEqualByComparingTo("75.00");

        WalletTransaction persistedTx = walletTransactionRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElseThrow();
        assertThat(persistedTx.getType()).isEqualTo(TransactionType.TOP_UP);
        assertThat(persistedTx.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(persistedTx.getBalanceBefore()).isEqualByComparingTo("50.00");
        assertThat(persistedTx.getBalanceAfter()).isEqualByComparingTo("75.00");
        assertThat(walletTransactionRepository.count()).isEqualTo(1);
        verify(stripeService, times(1)).charge(eq(cardNumber), eq(topUpAmount));
    }

    @Test
    void shouldNotMutateWalletBalanceWhenStripeFails() {
        // Arrange
        Wallet wallet = walletRepository.save(
                new Wallet("EUR", new BigDecimal("50.00"))
        );
        BigDecimal topUpAmount = new BigDecimal("5.00");
        TopUpRequest request = new TopUpRequest("4000000000000002", topUpAmount);

        when(stripeService.charge(any(), any()))
                .thenThrow(new StripeServiceException());

        // Act & Assert
        assertThatThrownBy(() -> walletTopUpService.topUp(
                wallet.getId(),
                "idem-" + UUID.randomUUID(),
                request
        )).isInstanceOf(StripeServiceException.class);

        Wallet persistedWallet = walletRepository.findById(wallet.getId()).orElseThrow();
        assertThat(persistedWallet.getBalance()).isEqualByComparingTo("50.00");
        assertThat(walletTransactionRepository.count()).isZero();
    }
}