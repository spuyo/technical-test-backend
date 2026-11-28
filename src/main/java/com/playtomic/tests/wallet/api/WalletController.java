package com.playtomic.tests.wallet.api;

import com.playtomic.tests.wallet.api.dto.WalletResponse;
import com.playtomic.tests.wallet.service.WalletQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/wallets")
public class WalletController {

    private static final Logger log = LoggerFactory.getLogger(WalletController.class);

    private final WalletQueryService walletQueryService;

    public WalletController(WalletQueryService walletQueryService) {
        this.walletQueryService = walletQueryService;
    }

    @GetMapping("/{walletId}")
    public ResponseEntity<WalletResponse> getWallet(@PathVariable("walletId") UUID walletId) {
        log.debug("Received GET /wallets/{}", walletId);
        WalletResponse response = walletQueryService.getWallet(walletId);
        log.debug("Returned wallet {} with status {}", response.id(), response.status());
        return ResponseEntity.ok(response);
    }
}