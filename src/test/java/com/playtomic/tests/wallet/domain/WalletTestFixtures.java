package com.playtomic.tests.wallet.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

class WalletTestFixtures {

    static Wallet activeWalletWithId(UUID id, String currency, BigDecimal initialBalance) {
        Wallet wallet = new Wallet(currency, initialBalance);
        wallet.id = id;
        wallet.createdAt = Instant.now();
        wallet.updatedAt = Instant.now();
        return wallet;
    }
}