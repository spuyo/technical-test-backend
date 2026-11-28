package com.playtomic.tests.wallet.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Document(collection = "wallets")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Wallet {

    @Id
    private UUID id;

    @Field(name = "balance", targetType = FieldType.DECIMAL128)
    private BigDecimal balance;

    @Field(name = "currency")
    private String currency;

    @Field(name = "status")
    private WalletStatus status;

    @Version
    @Field(name = "version")
    private Long version;

    @CreatedDate
    @Field(name = "created_at")
    private Instant createdAt;

    @LastModifiedDate
    @Field(name = "updated_at")
    private Instant updatedAt;

    public Wallet(String currency, BigDecimal initialBalance) {
        this.id = UUID.randomUUID();
        this.currency = Objects.requireNonNull(currency, "currency must not be null").toUpperCase();
        BigDecimal safeBalance = Objects.requireNonNull(initialBalance, "initialBalance must not be null");
        if (safeBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Initial balance cannot be negative");
        }
        this.balance = safeBalance;
        this.status = WalletStatus.ACTIVE;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void credit(BigDecimal amount) {
        validateActive();
        validatePositiveAmount(amount);
        this.balance = this.balance.add(amount);
        this.updatedAt = Instant.now();
    }

    private void validateActive() {
        if (this.status != WalletStatus.ACTIVE) {
            throw new IllegalStateException("Wallet is not active: " + this.status);
        }
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }
}