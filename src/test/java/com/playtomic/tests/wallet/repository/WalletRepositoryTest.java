package com.playtomic.tests.wallet.repository;

import com.playtomic.tests.wallet.domain.TransactionStatus;
import com.playtomic.tests.wallet.domain.TransactionType;
import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.domain.WalletTransaction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataMongoTest
@ActiveProfiles("test")
class WalletRepositoryTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository transactionRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void shouldPersistWalletAndTransaction() {
        Wallet wallet = walletRepository.save(new Wallet("EUR", BigDecimal.ZERO));

        BigDecimal before = wallet.getBalance();
        BigDecimal topUpAmount = new BigDecimal("25.00");
        wallet.credit(topUpAmount);
        Wallet updated = walletRepository.save(wallet);

        WalletTransaction tx = transactionRepository.save(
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
        Wallet wallet = walletRepository.save(new Wallet("EUR", BigDecimal.ZERO));
        Wallet otherWallet = walletRepository.save(new Wallet("EUR", BigDecimal.ZERO));

        WalletTransaction first = transactionRepository.save(new WalletTransaction(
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

        WalletTransaction second = transactionRepository.save(new WalletTransaction(
                wallet.getId(),
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                new BigDecimal("20.00"),
                new BigDecimal("10.00"),
                new BigDecimal("30.00"),
                "pay_2",
                "key-2"
        ));

        transactionRepository.save(new WalletTransaction(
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
        mongoTemplate.indexOps(WalletTransaction.class)
                .ensureIndex(new Index().on("idempotency_key", Sort.Direction.ASC).unique());

        UUID walletId = walletRepository.save(new Wallet("EUR", BigDecimal.ZERO)).getId();

        transactionRepository.save(new WalletTransaction(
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
                BigDecimal.ZERO,
                new BigDecimal("15.00"),
                "pay_11",
                "same-key"
        );

        assertThatThrownBy(() -> transactionRepository.save(duplicate))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void shouldDetectConcurrentModificationViaOptimisticLocking() {
        UUID walletId = walletRepository.save(new Wallet("EUR", new BigDecimal("10.00"))).getId();

        Wallet firstLoad = walletRepository.findById(walletId).orElseThrow();
        Wallet secondLoad = walletRepository.findById(walletId).orElseThrow();

        firstLoad.credit(new BigDecimal("5.00"));
        walletRepository.save(firstLoad);

        secondLoad.credit(new BigDecimal("8.00"));

        assertThatThrownBy(() -> walletRepository.save(secondLoad))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }
}