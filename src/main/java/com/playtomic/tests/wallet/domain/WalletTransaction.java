package com.playtomic.tests.wallet.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Document(collection = "wallet_transactions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WalletTransaction {

    @Id
    private UUID id;

    @Field(name = "wallet_id")
    private UUID walletId;

    @Field(name = "type")
    private TransactionType type;

    @Field(name = "status")
    private TransactionStatus status;

    @Field(name = "amount", targetType = FieldType.DECIMAL128)
    private BigDecimal amount;

    @Field(name = "balance_before", targetType = FieldType.DECIMAL128)
    private BigDecimal balanceBefore;

    @Field(name = "balance_after", targetType = FieldType.DECIMAL128)
    private BigDecimal balanceAfter;

    @Field(name = "external_payment_id")
    private String externalPaymentId;

    @Indexed(unique = true, sparse = true)
    @Field(name = "idempotency_key")
    private String idempotencyKey;

    @Field(name = "created_at")
    private Instant createdAt;

    public WalletTransaction(
            UUID walletId,
            TransactionType type,
            TransactionStatus status,
            BigDecimal amount,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter,
            String externalPaymentId,
            String idempotencyKey
    ) {
        this.id = UUID.randomUUID();
        this.walletId = Objects.requireNonNull(walletId, "walletId must not be null");
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.amount = Objects.requireNonNull(amount, "amount must not be null");
        this.balanceBefore = Objects.requireNonNull(balanceBefore, "balanceBefore must not be null");
        this.balanceAfter = Objects.requireNonNull(balanceAfter, "balanceAfter must not be null");
        this.externalPaymentId = externalPaymentId;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Instant.now();
    }
}