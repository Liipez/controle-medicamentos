package br.com.controlemedicamentos.compartilhado;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cifra campos sensíveis (dados de saúde, LGPD art. 11) antes de gravar no banco.
 *
 * <p>AES-256-GCM: cada valor recebe um IV aleatório de 12 bytes, gravado na frente
 * do texto cifrado ({@code IV || cifra || tag}). O GCM também autentica: um byte
 * adulterado no banco faz a leitura falhar em vez de devolver lixo.
 *
 * <p>É um bean Spring: o Spring Boot entrega ao Hibernate um container de beans,
 * então a chave chega por injeção.
 */
@Component
@Converter
public class CampoSensivelConverter implements AttributeConverter<String, byte[]> {

    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_TAG_BITS = 128;

    private final SecretKeySpec chave;
    private final SecureRandom aleatorio = new SecureRandom();

    public CampoSensivelConverter(@Value("${app.criptografia.chave}") String chaveBase64) {
        byte[] bytes = Base64.getDecoder().decode(chaveBase64);
        if (bytes.length != 32) {
            throw new IllegalStateException("app.criptografia.chave deve ter 32 bytes (AES-256) em Base64");
        }
        this.chave = new SecretKeySpec(bytes, "AES");
    }

    @Override
    public byte[] convertToDatabaseColumn(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher cifra = Cipher.getInstance(ALGORITMO);
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            byte[] cifrado = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar campo sensível", e);
        }
    }

    @Override
    public String convertToEntityAttribute(byte[] valor) {
        if (valor == null) {
            return null;
        }
        try {
            Cipher cifra = Cipher.getInstance(ALGORITMO);
            cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, valor, 0, TAMANHO_IV));
            byte[] texto = cifra.doFinal(valor, TAMANHO_IV, valor.length - TAMANHO_IV);
            return new String(texto, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao decifrar campo sensível (chave errada ou dado adulterado)", e);
        }
    }
}
