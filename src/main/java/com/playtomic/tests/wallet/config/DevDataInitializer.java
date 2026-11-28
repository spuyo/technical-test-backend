package com.playtomic.tests.wallet.config;

import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.repository.WalletRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;

@Slf4j
@Configuration
@Profile("develop")
public class DevDataInitializer {

    @Bean
    CommandLineRunner seedDefaultWallet(WalletRepository walletRepository) {
        return args -> {
            long existingWallets = walletRepository.count();
            if (existingWallets == 0) {
                Wallet wallet = walletRepository.save(new Wallet("EUR", new BigDecimal("50.0000")));
                log.info("Seeded sample wallet for develop profile: id={}, balance={} {}",
                        wallet.getId(), wallet.getBalance(), wallet.getCurrency());
            } else {
                walletRepository.findAll().stream().findFirst().ifPresent(existing ->
                        log.info("Develop seed skipped ({} wallet(s) present). Sample wallet id={}, balance={} {}",
                                existingWallets, existing.getId(), existing.getBalance(), existing.getCurrency())
                );
            }
        };
    }
}