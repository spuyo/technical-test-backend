package com.playtomic.tests.wallet.repository;

import com.playtomic.tests.wallet.domain.WalletTransaction;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface WalletTransactionRepository extends MongoRepository<WalletTransaction, UUID> {

    Optional<WalletTransaction> findByIdempotencyKey(String idempotencyKey);

    List<WalletTransaction> findByWalletIdOrderByCreatedAtDesc(UUID walletId);
}