package com.playtomic.tests.wallet.repository;

import com.playtomic.tests.wallet.domain.Wallet;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.UUID;

public interface WalletRepository extends MongoRepository<Wallet, UUID> {
}