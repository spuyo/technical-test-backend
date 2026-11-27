package com.playtomic.tests.wallet.api;

import com.playtomic.tests.wallet.api.dto.TopUpRequest;
import com.playtomic.tests.wallet.api.dto.TopUpResponse;
import com.playtomic.tests.wallet.api.dto.WalletResponse;
import com.playtomic.tests.wallet.service.WalletQueryService;
import com.playtomic.tests.wallet.service.WalletTopUpService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Validated
@RestController
@RequestMapping("/wallets")
public class WalletController {

    private static final Logger log = LoggerFactory.getLogger(WalletController.class);

    private final WalletQueryService walletQueryService;
    private final WalletTopUpService walletTopUpService;

    public WalletController(WalletQueryService walletQueryService, WalletTopUpService walletTopUpService) {
        this.walletQueryService = walletQueryService;
        this.walletTopUpService = walletTopUpService;
    }

    @GetMapping("/{walletId}")
    public ResponseEntity<WalletResponse> getWallet(@PathVariable("walletId") UUID walletId) {
        log.debug("Received GET /wallets/{}", walletId);
        WalletResponse response = walletQueryService.getWallet(walletId);
        log.debug("Returned wallet {} with status {}", response.id(), response.status());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{walletId}/top-ups")
    public ResponseEntity<TopUpResponse> topUp(
            @PathVariable UUID walletId,
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
            @Valid @RequestBody TopUpRequest request
    ) {
        log.debug("Received POST /wallets/{}/top-ups with idempotencyKey={}", walletId, idempotencyKey);
        TopUpResponse response = walletTopUpService.topUp(walletId, idempotencyKey, request);
        log.debug("Completed top-up for wallet {} with transactionId={}", response.walletId(), response.transactionId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}