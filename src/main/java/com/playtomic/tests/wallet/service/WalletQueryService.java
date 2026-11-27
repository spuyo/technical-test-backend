package com.playtomic.tests.wallet.service;

import com.playtomic.tests.wallet.api.dto.WalletResponse;
import com.playtomic.tests.wallet.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class WalletQueryService {

    private final WalletRepository walletRepository;

    public WalletQueryService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    public WalletResponse getWallet(UUID walletId) {
        return walletRepository.findById(walletId)
                .map(WalletResponse::from)
                .orElseThrow(() -> new WalletNotFoundException(walletId));
    }
}