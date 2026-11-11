package br.com.controlemedicamentos;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.dose.GeradorDeDosesService;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Janela deslizante com banco real, "viajando no tempo" com o RelogioDeTeste. */
@IntegracaoTest
@Transactional
class GeradorDeDosesIT {

    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    @Autowired GeradorDeDosesService gerador;
    @Autowired RelogioDeTeste relogio;
    @Autowired PacienteRepository pacientes;
    @Autowired MedicamentoRepository medicamentos;
    @Autowired PosologiaRepository posologias;
    @Autowired DoseRepository doses;

    Paciente paciente;
    Medicamento medicamento;

    @BeforeEach
    void setUp() {
        paciente = pacientes.save(new Paciente("Dona Maria", null));
        medicamento = medicamentos.save(new Medicamento(paciente, "Losartana", UnidadeMedida.COMPRIMIDO));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void geraSeteDiasAFrenteSemCriarDosesNoPassado() {
        // Agora: dia 11 às 09:00. A dose das 08:00 de hoje já passou: não deve ser criada.
        relogio.definir(sp(11, 9));
        Posologia p = posologias.save(Posologia.horariosFixos(medicamento, BigDecimal.ONE,
                List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)), LocalDate.of(2026, 11, 10), null, SP));

        int criadas = gerador.gerarParaPosologia(p.getId());

        // 20:00 do dia 11 + 2 por dia nos dias 12 a 17 + 08:00 do dia 18 = 1 + 12 + 1
        assertThat(criadas).isEqualTo(14);
        List<Dose> geradas = dosesDoPaciente();
        assertThat(horaLocal(geradas.get(0))).isEqualTo("2026-11-11T20:00");
        assertThat(horaLocal(geradas.get(geradas.size() - 1))).isEqualTo("2026-11-18T08:00");
        assertThat(p.getDosesGeradasAte()).isEqualTo(sp(18, 9));
    }

    @Test
    void rodarDeNovoNoMesmoMomentoNaoCriaNada() {
        relogio.definir(sp(11, 9));
        Posologia p = posologias.save(Posologia.horariosFixos(medicamento, BigDecimal.ONE,
                List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)), LocalDate.of(2026, 11, 10), null, SP));

        gerador.gerarParaPosologia(p.getId());
        int segundaVez = gerador.gerarParaPosologia(p.getId());

        assertThat(segundaVez).isZero();
        assertThat(dosesDoPaciente()).hasSize(14);
    }

    @Test
    void noDiaSeguinteSoCriaODiaQueEntrouNaJanela() {
        relogio.definir(sp(11, 9));
        Posologia p = posologias.save(Posologia.horariosFixos(medicamento, BigDecimal.ONE,
                List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)), LocalDate.of(2026, 11, 10), null, SP));
        gerador.gerarParaPosologia(p.getId());

        relogio.avancar(Duration.ofDays(1));
        int novas = gerador.gerarParaPosologia(p.getId());

        // Entram 20:00 do dia 18 e 08:00 do dia 19
        assertThat(novas).isEqualTo(2);
        assertThat(dosesDoPaciente()).hasSize(16);
    }

    @Test
    void tratamentoComFimParaDeGerarQuandoAcaba() {
        // Antibiótico: a cada 8h, começando 06:00 do dia 12, por 2 dias (12 e 13) = 6 doses
        relogio.definir(sp(11, 9));
        Posologia p = posologias.save(Posologia.aCadaHoras(medicamento, BigDecimal.ONE, 8, LocalTime.of(6, 0),
                LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 13), SP));

        assertThat(gerador.gerarParaPosologia(p.getId())).isEqualTo(6);

        relogio.avancar(Duration.ofDays(10));
        assertThat(gerador.gerarParaPosologia(p.getId())).isZero();
        assertThat(dosesDoPaciente()).hasSize(6);
    }

    @Test
    void posologiaEncerradaNaoGeraDoses() {
        relogio.definir(sp(11, 9));
        Posologia p = Posologia.horariosFixos(medicamento, BigDecimal.ONE, List.of(LocalTime.of(8, 0)),
                LocalDate.of(2026, 11, 10), null, SP);
        p.encerrar();
        p = posologias.save(p);

        assertThat(gerador.gerarParaPosologia(p.getId())).isZero();
    }

    @Test
    void jobEncontraSoAsPosologiasComJanelaIncompleta() {
        relogio.definir(sp(11, 9));
        Posologia jaGerada = posologias.save(Posologia.horariosFixos(medicamento, BigDecimal.ONE,
                List.of(LocalTime.of(8, 0)), LocalDate.of(2026, 11, 10), null, SP));
        Posologia nova = posologias.save(Posologia.horariosFixos(medicamento, BigDecimal.ONE,
                List.of(LocalTime.of(12, 0)), LocalDate.of(2026, 11, 10), null, SP));
        gerador.gerarParaPosologia(jaGerada.getId());

        assertThat(gerador.posologiasPendentes()).contains(nova.getId()).doesNotContain(jaGerada.getId());
    }

    private List<Dose> dosesDoPaciente() {
        return doses.findByPacienteIdAndAgendadaParaBetweenOrderByAgendadaPara(
                paciente.getId(), Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2027-12-31T00:00:00Z"));
    }

    private static String horaLocal(Dose dose) {
        return dose.getAgendadaPara().atZone(SP).toLocalDateTime().toString();
    }

    private static Instant sp(int diaDeNovembro, int hora) {
        return LocalDateTime.of(2026, 11, diaDeNovembro, hora, 0).atZone(SP).toInstant();
    }
}
