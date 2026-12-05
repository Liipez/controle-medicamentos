package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.dose.Dose;

import java.util.Collection;
import java.util.OptionalDouble;

/**
 * Contagem das doses por situação.
 *
 * <p>Adesão = tomadas ÷ (tomadas + puladas + perdidas). As pendentes ficam de fora: ainda
 * não deu a hora (ou ainda está dentro da tolerância), então não contam nem a favor nem contra.
 */
public record ResumoAdesao(int total, int tomadas, int puladas, int perdidas, int pendentes) {

    public static ResumoAdesao de(Collection<Dose> doses) {
        int tomadas = 0, puladas = 0, perdidas = 0, pendentes = 0;
        for (Dose d : doses) {
            switch (d.getStatus()) {
                case TOMADA -> tomadas++;
                case PULADA -> puladas++;
                case PERDIDA -> perdidas++;
                case PENDENTE -> pendentes++;
            }
        }
        return new ResumoAdesao(doses.size(), tomadas, puladas, perdidas, pendentes);
    }

    /** Vazio quando nenhuma dose venceu ainda (não dá para calcular). */
    public OptionalDouble adesao() {
        int vencidas = tomadas + puladas + perdidas;
        return vencidas == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) tomadas / vencidas);
    }
}
