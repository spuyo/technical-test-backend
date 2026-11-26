package com.playtomic.tests.wallet.repository;

import com.playtomic.tests.wallet.domain.TransactionStatus;
import com.playtomic.tests.wallet.domain.TransactionType;
import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.domain.WalletTransaction;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class WalletRepositoryTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository transactionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldPersistWalletAndTransaction() {
        Wallet wallet = walletRepository.saveAndFlush(new Wallet("EUR", BigDecimal.ZERO));

        BigDecimal before = wallet.getBalance();
        BigDecimal topUpAmount = new BigDecimal("25.00");
        wallet.credit(topUpAmount);
        Wallet updated = walletRepository.saveAndFlush(wallet);

        WalletTransaction tx = transactionRepository.saveAndFlush(
                new WalletTransaction(
                        updated.getId(),
                        TransactionType.TOP_UP,
                        TransactionStatus.COMPLETED,
                        topUpAmount,
                        before,
                        updated.getBalance(),
                        "pay_12345",
                        "idem-key-1"
                )
        );

        assertThat(updated.getId()).isNotNull();
        assertThat(updated.getVersion()).isEqualTo(1L);
        assertThat(updated.getBalance()).isEqualByComparingTo("25.00");
        assertThat(tx.getId()).isNotNull();
        assertThat(transactionRepository.findByIdempotencyKey("idem-key-1")).isPresent();
    }

    @Test
    void shouldFindTransactionsOrderedByCreatedAtDescForSpecificWallet() throws InterruptedException {
        Wallet wallet = walletRepository.saveAndFlush(new Wallet("EUR", BigDecimal.ZERO));
        Wallet otherWallet = walletRepository.saveAndFlush(new Wallet("EUR", BigDecimal.ZERO));

        WalletTransaction first = transactionRepository.saveAndFlush(new WalletTransaction(
                wallet.getId(),
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("10.00"),
                BigDecimal.ZERO,
                new BigDecimal("10.00"),
                "pay_1",
                "key-1"
        ));

        Thread.sleep(10);

        WalletTransaction second = transactionRepository.saveAndFlush(new WalletTransaction(
                wallet.getId(),
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("20.00"),
                new BigDecimal("10.00"),
                new BigDecimal("30.00"),
                "pay_2",
                "key-2"
        ));

        transactionRepository.saveAndFlush(new WalletTransaction(
                otherWallet.getId(),
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("50.00"),
                BigDecimal.ZERO,
                new BigDecimal("50.00"),
                "pay_other",
                "key-other"
        ));

        List<WalletTransaction> history = transactionRepository
                .findByWalletIdOrderByCreatedAtDesc(wallet.getId());

        assertThat(history).hasSize(2);
        assertThat(history).extracting(WalletTransaction::getId)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void shouldRejectDuplicateIdempotencyKeyAtDatabaseLevel() {
        UUID walletId = walletRepository.saveAndFlush(new Wallet("EUR", BigDecimal.ZERO)).getId();

        transactionRepository.saveAndFlush(new WalletTransaction(
                walletId,
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("15.00"),
                BigDecimal.ZERO,
                new BigDecimal("15.00"),
                "pay_10",
                "same-key"
        ));

        WalletTransaction duplicate = new WalletTransaction(
                walletId,
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("15.00"),
                new BigDecimal("15.00"),
                new BigDecimal("30.00"),
                "pay_11",
                "same-key"
        );

        assertThatThrownBy(() -> transactionRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldDetectConcurrentModificationViaOptimisticLocking() {
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        UUID walletId = txTemplate.execute(status ->
                walletRepository.saveAndFlush(new Wallet("EUR", new BigDecimal("10.00"))).getId()
        );

        Wallet firstLoad = txTemplate.execute(status ->
                walletRepository.findById(walletId).orElseThrow()
        );

        Wallet secondLoad = txTemplate.execute(status ->
                walletRepository.findById(walletId).orElseThrow()
        );

        firstLoad.credit(new BigDecimal("5.00"));
        txTemplate.executeWithoutResult(status -> {
            walletRepository.save(firstLoad);
        });

        secondLoad.credit(new BigDecimal("8.00"));

        assertThatThrownBy(() ->
                txTemplate.executeWithoutResult(status -> {
                    walletRepository.saveAndFlush(secondLoad);
                })
        ).isInstanceOfAny(
                ObjectOptimisticLockingFailureException.class,
                jakarta.persistence.OptimisticLockException.class
        );
    }

}