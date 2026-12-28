package br.com.controlemedicamentos.push;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** As chaves VAPID: só existem com app.notificacoes.push.habilitado=true (sem elas, não há aviso no celular). */
@Configuration
@ConditionalOnProperty(name = "app.notificacoes.push.habilitado", havingValue = "true")
class PushConfig {

    @Bean
    Vapid vapid(@Value("${app.notificacoes.push.chave-publica}") String publica,
                @Value("${app.notificacoes.push.chave-privada}") String privada,
                @Value("${app.notificacoes.push.assunto}") String assunto) {
        return new Vapid(publica, privada, assunto);
    }
}
