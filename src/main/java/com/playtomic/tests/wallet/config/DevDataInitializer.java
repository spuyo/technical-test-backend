package com.playtomic.tests.wallet.config;

import com.playtomic.tests.wallet.domain.Wallet;
import com.playtomic.tests.wallet.repository.WalletRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;

@Configuration
@Profile("develop")
public class DevDataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DevDataInitializer.class);

    @Bean
    CommandLineRunner seedDefaultWallet(WalletRepository walletRepository) {
        return args -> {
            if (walletRepository.count() == 0) {
                Wallet wallet = walletRepository.save(new Wallet("EUR", new BigDecimal("50.0000")));
                log.info("Seeded sample wallet for develop profile: id={}, balance={} {}",
                        wallet.getId(), wallet.getBalance(), wallet.getCurrency());
            }
        };
    }
}