package br.com.controlemedicamentos.push;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Cifra a mensagem para o aparelho, como manda a especificação do Web Push (RFC 8291, "aes128gcm"):
 * só o celular que se inscreveu consegue ler; o serviço de push (Google, Apple, Mozilla) só repassa.
 */
final class CriptografiaPush {

    private static final int TAMANHO_REGISTRO = 4096;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private CriptografiaPush() {
    }

    /** Cifra com uma chave e um "salt" novos a cada envio. */
    static byte[] cifrar(byte[] texto, byte[] uaPublica, byte[] authSecret) {
        byte[] salt = new byte[16];
        ALEATORIO.nextBytes(salt);
        return cifrar(texto, uaPublica, authSecret, ChavesEc.novoPar(), salt);
    }

    static byte[] cifrar(byte[] texto, byte[] uaPublica, byte[] authSecret, KeyPair servidor, byte[] salt) {
        try {
            byte[] asPublica = ChavesEc.bytes(servidor.getPublic());

            KeyAgreement ecdh = KeyAgreement.getInstance("ECDH");
            ecdh.init(servidor.getPrivate());
            ecdh.doPhase(ChavesEc.publica(uaPublica), true);
            byte[] segredo = ecdh.generateSecret();

            byte[] prkChave = hmac(authSecret, segredo);
            byte[] infoChave = juntar("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), uaPublica, asPublica);
            byte[] ikm = expandir(prkChave, infoChave, 32);

            byte[] prk = hmac(salt, ikm);
            byte[] cek = expandir(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
            byte[] nonce = expandir(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
            byte[] cifrado = aes.doFinal(juntar(texto, new byte[] {0x02}));   // 0x02: último registro

            ByteBuffer cabecalho = ByteBuffer.allocate(16 + 4 + 1 + asPublica.length)
                    .put(salt).putInt(TAMANHO_REGISTRO).put((byte) asPublica.length).put(asPublica);
            return juntar(cabecalho.array(), cifrado);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível cifrar o aviso", e);
        }
    }

    private static byte[] hmac(byte[] chave, byte[] dados) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(chave, "HmacSHA256"));
        return mac.doFinal(dados);
    }

    /** HKDF-Expand para no máximo 32 bytes (um bloco só). */
    private static byte[] expandir(byte[] prk, byte[] info, int tamanho) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, juntar(info, new byte[] {0x01})), tamanho);
    }

    private static byte[] juntar(byte[]... partes) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        for (byte[] p : partes) {
            saida.writeBytes(p);
        }
        return saida.toByteArray();
    }
}
