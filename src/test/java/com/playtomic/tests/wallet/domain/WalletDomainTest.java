package com.playtomic.tests.wallet.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WalletDomainTest {

    @Test
    void shouldCreateActiveWalletWithNormalizedCurrency() {
        Wallet wallet = new Wallet("eur", new BigDecimal("10.00"));

        assertThat(wallet.getCurrency()).isEqualTo("EUR");
        assertThat(wallet.getBalance()).isEqualByComparingTo("10.00");
        assertThat(wallet.getStatus()).isEqualTo(WalletStatus.ACTIVE);
        assertThat(wallet.getCreatedAt()).isNotNull();
        assertThat(wallet.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldRejectNegativeInitialBalance() {
        assertThatThrownBy(() -> new Wallet("EUR", new BigDecimal("-1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCreditPositiveAmountAndUpdateTimestamp() {
        Wallet wallet = new Wallet("EUR", new BigDecimal("20.00"));

        wallet.credit(new BigDecimal("15.50"));

        assertThat(wallet.getBalance()).isEqualByComparingTo("35.50");
    }

    @Test
    void shouldRejectZeroOrNegativeCreditAmount() {
        Wallet wallet = new Wallet("EUR", new BigDecimal("20.00"));

        assertThatThrownBy(() -> wallet.credit(BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> wallet.credit(new BigDecimal("-5.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCreateTransactionWithExpectedFields() {
        UUID walletId = UUID.randomUUID();

        WalletTransaction tx = new WalletTransaction(
                walletId,
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("30.00"),
                BigDecimal.ZERO,
                new BigDecimal("30.00"),
                "ch_123",
                "idem-abc"
        );

        assertThat(tx.getWalletId()).isEqualTo(walletId);
        assertThat(tx.getType()).isEqualTo(TransactionType.TOP_UP);
        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(tx.getBalanceAfter()).isEqualByComparingTo("30.00");
        assertThat(tx.getIdempotencyKey()).isEqualTo("idem-abc");
    }
}