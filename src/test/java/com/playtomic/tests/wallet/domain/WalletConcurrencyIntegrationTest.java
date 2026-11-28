package com.playtomic.tests.wallet.domain;

import com.playtomic.tests.wallet.repository.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class WalletConcurrencyIntegrationTest {

    @Autowired
    private WalletRepository walletRepository;

    @Test
    void shouldDetectConcurrentModificationViaOptimisticLockingVersion() {
        UUID walletId = walletRepository.save(
                new Wallet("EUR", new BigDecimal("100.00"))
        ).getId();

        Wallet firstReader = walletRepository.findById(walletId).orElseThrow();
        Wallet secondReader = walletRepository.findById(walletId).orElseThrow();

        firstReader.credit(new BigDecimal("20.00"));
        walletRepository.save(firstReader);

        secondReader.credit(new BigDecimal("10.00"));
        assertThatThrownBy(() -> walletRepository.save(secondReader))
                .isInstanceOf(OptimisticLockingFailureException.class);

        Wallet latest = walletRepository.findById(walletId).orElseThrow();
        assertThat(latest.getBalance()).isEqualByComparingTo("120.00");
    }
}