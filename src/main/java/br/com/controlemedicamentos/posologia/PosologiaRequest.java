package br.com.controlemedicamentos.posologia;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * A receita como o médico escreveu. Dois formatos:
 * <ul>
 *   <li>HORARIOS_FIXOS: informe {@code horarios}, ex.: ["08:00", "20:00"]</li>
 *   <li>INTERVALO: informe {@code intervaloHoras} e {@code horarioInicio}, ex.: 8 e "06:00"</li>
 * </ul>
 */
@Schema(example = """
        {
          "tipo": "HORARIOS_FIXOS",
          "quantidadePorDose": 1,
          "horarios": ["08:00", "20:00"],
          "dataInicio": "2026-12-05",
          "dataFim": null,
          "toleranciaMinutos": 30
        }
        """)
public record PosologiaRequest(
        @NotNull TipoPosologia tipo,

        @NotNull @DecimalMin("0.01") @Digits(integer = 6, fraction = 2)
        @Schema(description = "Na unidade do medicamento (ex.: 1 comprimido, 0.5 comprimido, 20 gotas)")
        BigDecimal quantidadePorDose,

        @Min(1) @Max(168)
        @Schema(description = "Só INTERVALO: de quantas em quantas horas")
        Integer intervaloHoras,

        @Schema(description = "Só INTERVALO: horário da primeira dose", type = "string", example = "06:00")
        LocalTime horarioInicio,

        @Size(max = 24)
        @Schema(description = "Só HORARIOS_FIXOS", example = "[\"08:00\", \"20:00\"]")
        List<@NotNull LocalTime> horarios,

        @Schema(description = "Padrão: hoje")
        LocalDate dataInicio,

        @Schema(description = "Vazio = uso contínuo")
        LocalDate dataFim,

        @Min(5) @Max(720)
        @Schema(description = "Minutos sem confirmação até a dose virar PERDIDA e a família ser avisada. Padrão: 30")
        Integer toleranciaMinutos
) {
}
