package com.playtomic.tests.wallet.api.dto;

import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.domain.WalletTransaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TopUpResponse(
        UUID transactionId,
        UUID walletId,
        BigDecimal amount,
        BigDecimal balance,
        String idempotencyKey,
        Instant createdAt
) {
    public static TopUpResponse from(Wallet wallet, WalletTransaction tx) {
        return new TopUpResponse(
                tx.getId(),
                wallet.getId(),
                tx.getAmount(),
                wallet.getBalance(),
                tx.getIdempotencyKey(),
                tx.getCreatedAt()
        );
    }
}