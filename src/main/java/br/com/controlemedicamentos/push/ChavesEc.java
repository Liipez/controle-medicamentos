package br.com.controlemedicamentos.push;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

/**
 * Chaves da curva P-256 no formato que o Web Push usa: a pública como ponto "não comprimido"
 * (65 bytes: 0x04 + x + y) e a privada como os 32 bytes do número secreto.
 */
final class ChavesEc {

    private static final ECParameterSpec P256 = parametros();

    private ChavesEc() {
    }

    static KeyPair novoPar() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("EC");
            gerador.initialize(new ECGenParameterSpec("secp256r1"));
            return gerador.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static ECPublicKey publica(byte[] ponto) {
        if (ponto.length != 65 || ponto[0] != 0x04) {
            throw new IllegalArgumentException("Chave pública inválida");
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(ponto, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(ponto, 33, 65));
        try {
            return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Chave pública inválida", e);
        }
    }

    static ECPrivateKey privada(byte[] d) {
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC")
                    .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, d), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Chave privada inválida", e);
        }
    }

    static byte[] bytes(PublicKey chave) {
        ECPoint w = ((ECPublicKey) chave).getW();
        byte[] saida = new byte[65];
        saida[0] = 0x04;
        copiar32(w.getAffineX(), saida, 1);
        copiar32(w.getAffineY(), saida, 33);
        return saida;
    }

    static byte[] bytesPrivada(PrivateKey chave) {
        byte[] saida = new byte[32];
        copiar32(((ECPrivateKey) chave).getS(), saida, 0);
        return saida;
    }

    /** Escreve o número em exatamente 32 bytes (o BigInteger pode vir com um zero a mais ou bytes a menos). */
    private static void copiar32(BigInteger n, byte[] destino, int inicio) {
        byte[] b = n.toByteArray();
        int tamanho = Math.min(b.length, 32);
        System.arraycopy(b, b.length - tamanho, destino, inicio + 32 - tamanho, tamanho);
    }

    private static ECParameterSpec parametros() {
        try {
            AlgorithmParameters p = AlgorithmParameters.getInstance("EC");
            p.init(new ECGenParameterSpec("secp256r1"));
            return p.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
