package br.com.controlemedicamentos.push;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/** Confere a cifra com o exemplo oficial da especificação do Web Push (RFC 8291, seção 5). */
class CriptografiaPushTest {

    static final Base64.Decoder B64 = Base64.getUrlDecoder();

    @Test
    void cifraIgualAoExemploDaRfc8291() {
        byte[] texto = "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8);
        byte[] uaPublica = B64.decode("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        byte[] auth = B64.decode("BTBZMqHH6r4Tts7J_aSIgg");
        KeyPair servidor = new KeyPair(
                ChavesEc.publica(B64.decode("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8")),
                ChavesEc.privada(B64.decode("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")));
        byte[] salt = B64.decode("DGv6ra1nlYgDCS1FRnbzlw");

        byte[] corpo = CriptografiaPush.cifrar(texto, uaPublica, auth, servidor, salt);

        assertThat(Base64.getUrlEncoder().withoutPadding().encodeToString(corpo)).isEqualTo(
                "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml"
                + "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT"
                + "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void cadaEnvioUsaChaveESaltNovos() {
        byte[] uaPublica = ChavesEc.bytes(ChavesEc.novoPar().getPublic());
        byte[] auth = new byte[16];
        byte[] a = CriptografiaPush.cifrar("oi".getBytes(StandardCharsets.UTF_8), uaPublica, auth);
        byte[] b = CriptografiaPush.cifrar("oi".getBytes(StandardCharsets.UTF_8), uaPublica, auth);

        assertThat(a).hasSize(86 + 2 + 1 + 16).isNotEqualTo(b);
    }
}
