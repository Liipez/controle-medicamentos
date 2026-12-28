package br.com.controlemedicamentos.config;

import br.com.controlemedicamentos.auth.TokenService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.List;

/**
 * API stateless com JWT assinado por HMAC-SHA256.
 *
 * <p>O encoder é usado pelo {@link TokenService} no cadastro/login; o decoder
 * valida o token de toda requisição.
 */
@Configuration
@EnableWebSecurity
public class SegurancaConfig {

    private static final String[] ROTAS_PUBLICAS = {
            "/api/auth/**",
            "/api/push/chave-publica",
            "/actuator/health/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    };

    @Bean
    SecurityFilterChain filtroSeguranca(HttpSecurity http) throws Exception {
        return http
                .cors(Customizer.withDefaults())   // o front roda em outro endereço
                .csrf(csrf -> csrf.disable()) // sem cookies de sessão: CSRF não se aplica
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(ROTAS_PUBLICAS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> { }))
                .build();
    }

    /** Só o endereço do front (CORS_ORIGENS) pode chamar a API pelo navegador.
     *  O nome do método importa: o .cors() do Spring procura um bean chamado "corsConfigurationSource". */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.origens}") List<String> origens) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origens);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", config);
        return fonte;
    }

    @Bean
    SecretKey chaveJwt(@Value("${app.seguranca.jwt-segredo}") String segredoBase64) {
        byte[] bytes = Base64.getDecoder().decode(segredoBase64);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.seguranca.jwt-segredo precisa de pelo menos 256 bits (32 bytes) em Base64");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey chaveJwt, UsuarioRepository usuarios) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(chaveJwt).macAlgorithm(MacAlgorithm.HS256).build();
        // Além da assinatura e da validade (exp), confere que o token foi emitido por esta API
        // e que não é de antes da última troca de senha.
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(TokenService.EMISSOR),
                new TokenDepoisDaSenhaValidator(usuarios)));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey chaveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chaveJwt));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        // {bcrypt} por padrão, com prefixo: permite migrar para Argon2 sem invalidar senhas.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
