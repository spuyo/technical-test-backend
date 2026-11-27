package com.playtomic.tests.wallet.domain;

import com.playtomic.tests.wallet.repository.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class WalletConcurrencyIntegrationTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldDetectConcurrentModificationViaOptimisticLockingVersion() {
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);

        UUID walletId = txTemplate.execute(status -> {
            Wallet saved = walletRepository.saveAndFlush(
                    new Wallet("EUR", new BigDecimal("100.00"))
            );
            return saved.getId();
        });

        Wallet firstReader = walletRepository.findById(walletId).orElseThrow();
        Wallet secondReader = walletRepository.findById(walletId).orElseThrow();

        txTemplate.executeWithoutResult(status -> {
            firstReader.credit(new BigDecimal("20.00"));
            walletRepository.saveAndFlush(firstReader);
        });

        assertThatThrownBy(() -> txTemplate.executeWithoutResult(status -> {
            secondReader.credit(new BigDecimal("10.00"));
            walletRepository.saveAndFlush(secondReader);
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        Wallet latest = walletRepository.findById(walletId).orElseThrow();
        assertThat(latest.getBalance()).isEqualByComparingTo("120.00");
    }
}