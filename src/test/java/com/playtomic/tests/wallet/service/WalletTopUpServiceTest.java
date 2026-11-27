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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletTopUpServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletTransactionRepository transactionRepository;

    @Mock
    private StripeService stripeService;

    @InjectMocks
    private WalletTopUpService walletTopUpService;

    private UUID walletId;
    private Wallet wallet;

    @BeforeEach
    void setUp() throws Exception {
        walletId = UUID.randomUUID();
        wallet = new Wallet("EUR", new BigDecimal("50.00"));
        Field idField = Wallet.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(wallet, walletId);
    }

    @Test
    void shouldTopUpWalletAndPersistTransaction() throws Exception {
        String idempotencyKey = "idem-123";
        TopUpRequest request = new TopUpRequest("4111222233334444", new BigDecimal("25.00"));

        when(transactionRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(WalletTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TopUpResponse response = walletTopUpService.topUp(walletId, idempotencyKey, request);

        assertThat(wallet.getBalance()).isEqualByComparingTo("75.00");
        assertThat(response.balance()).isEqualByComparingTo("75.00");
        assertThat(response.amount()).isEqualByComparingTo("25.00");
        assertThat(response.idempotencyKey()).isEqualTo(idempotencyKey);

        ArgumentCaptor<WalletTransaction> txCaptor = ArgumentCaptor.forClass(WalletTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        WalletTransaction savedTx = txCaptor.getValue();
        assertThat(savedTx.getType()).isEqualTo(TransactionType.TOP_UP);
        assertThat(savedTx.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(savedTx.getBalanceBefore()).isEqualByComparingTo("50.00");
        assertThat(savedTx.getBalanceAfter()).isEqualByComparingTo("75.00");
        assertThat(savedTx.getIdempotencyKey()).isEqualTo(idempotencyKey);

        verify(stripeService).charge("4111222233334444", new BigDecimal("25.00"));
    }

    @Test
    void shouldReturnExistingResponseWithoutChargingAgainWhenIdempotencyKeyExists() throws Exception {
        String idempotencyKey = "idem-duplicate";
        TopUpRequest request = new TopUpRequest("4111222233334444", new BigDecimal("25.00"));

        WalletTransaction existingTx = new WalletTransaction(
                walletId,
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("25.00"),
                new BigDecimal("50.00"),
                new BigDecimal("75.00"),
                "pay_existing",
                idempotencyKey
        );

        when(transactionRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.of(existingTx));
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));

        TopUpResponse response = walletTopUpService.topUp(walletId, idempotencyKey, request);

        assertThat(response.idempotencyKey()).isEqualTo(idempotencyKey);
        assertThat(response.amount()).isEqualByComparingTo("25.00");
        verify(stripeService, never()).charge(any(), any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void shouldNotSaveTransactionWhenStripeFails() throws Exception {
        String idempotencyKey = "idem-fail";
        TopUpRequest request = new TopUpRequest("4111222233334444", new BigDecimal("25.00"));

        when(transactionRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(stripeService.charge(any(), any())).thenThrow(new StripeServiceException());

        assertThatThrownBy(() -> walletTopUpService.topUp(walletId, idempotencyKey, request))
                .isInstanceOf(StripeServiceException.class);

        verify(transactionRepository, never()).save(any());
    }
}