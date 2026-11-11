package br.com.controlemedicamentos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Relógio injetável: o código pergunta a hora ao Clock em vez de Instant.now().
 * Nos testes, troca-se por um relógio fixo e dá para "viajar no tempo".
 */
@Configuration
public class RelogioConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
