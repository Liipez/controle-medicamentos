package br.com.controlemedicamentos;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.PostgreSQLContainer;

/** PostgreSQL real em container: mesmas migrations, mesmos CHECKs e índices de produção. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine");
    }

    /** Substitui o relógio do sistema em todos os testes de integração. */
    @Bean
    @Primary
    RelogioDeTeste relogioDeTeste() {
        return new RelogioDeTeste();
    }

    /** No lugar do e-mail de verdade: anota o que seria enviado. */
    @Bean
    EnviadorFalso enviadorFalso() {
        return new EnviadorFalso();
    }
}
