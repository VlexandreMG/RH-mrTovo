package com.mrtovo.backend.achat.bloc4.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Default non-dev boundary: fail closed until the real Bloc 3 adapter is connected. */
@Configuration(proxyBeanMethods = false)
@Profile("!dev")
public class ProformaValideeFallbackConfiguration {
    @Bean
    @ConditionalOnMissingBean(ProformaValideePort.class)
    ProformaValideePort proformaValideeNonConfigurePort() {
        return new ProformaValideeNonConfigurePort();
    }
}
