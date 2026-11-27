package com.playtomic.tests.wallet.service;

import com.playtomic.tests.wallet.api.dto.TopUpRequest;
import com.playtomic.tests.wallet.api.dto.TopUpResponse;
import com.playtomic.tests.wallet.domain.TransactionStatus;
import com.playtomic.tests.wallet.domain.TransactionType;
import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.domain.WalletTransaction;
import com.playtomic.tests.wallet.repository.WalletRepository;
import com.playtomic.tests.wallet.repository.WalletTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class WalletTopUpService {

    private static final Logger log = LoggerFactory.getLogger(WalletTopUpService.class);

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final StripeService stripeService;

    public WalletTopUpService(
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            StripeService stripeService
    ) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.stripeService = stripeService;
    }

    @Transactional
    public TopUpResponse topUp(UUID walletId, String idempotencyKey, TopUpRequest request) {
        log.debug("Processing top-up for walletId={} with idempotencyKey={}", walletId, idempotencyKey);

        var existingTx = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existingTx.isPresent()) {
            log.warn("Duplicate top-up detected for idempotencyKey={}, returning existing transaction {}",
                    idempotencyKey, existingTx.get().getId());
            Wallet wallet = walletRepository.findById(existingTx.get().getWalletId())
                    .orElseThrow(() -> new WalletNotFoundException(existingTx.get().getWalletId()));
            return TopUpResponse.from(wallet, existingTx.get());
        }

        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> {
                    log.warn("Top-up failed: wallet not found for walletId={}", walletId);
                    return new WalletNotFoundException(walletId);
                });

        BigDecimal balanceBefore = wallet.getBalance();
        wallet.credit(request.amount());
        BigDecimal balanceAfter = wallet.getBalance();

        Payment payment = stripeService.charge(request.creditCardNumber(), request.amount());
        String externalPaymentId = payment != null ? payment.getId() : null;

        WalletTransaction transaction = new WalletTransaction(
                wallet.getId(),
                TransactionType.TOP_UP,
                TransactionStatus.COMPLETED,
                request.amount(),
                balanceBefore,
                balanceAfter,
                externalPaymentId,
                idempotencyKey
        );

        try {
            walletRepository.save(wallet);
            WalletTransaction savedTx = transactionRepository.save(transaction);
            log.info("Top-up completed: transactionId={}, walletId={}, amount={}, balanceAfter={}",
                    savedTx.getId(), wallet.getId(), savedTx.getAmount(), balanceAfter);
            return TopUpResponse.from(wallet, savedTx);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent duplicate idempotencyKey={} detected on save, recovering existing transaction",
                    idempotencyKey);
            WalletTransaction recoveredTx = transactionRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> ex);
            return TopUpResponse.from(wallet, recoveredTx);
        }
    }
}