package br.com.controlemedicamentos;

import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.EstoqueRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoque;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoqueRepository;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.paciente.VinculoCuidado;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Monta dados de teste em poucas linhas: "Felipe cuida da Dona Maria, que toma
 * Losartana às 08:00 e às 20:00". Usado pelos testes de integração.
 */
@Component
public class Cenario {

    public static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    private final UsuarioRepository usuarios;
    private final PacienteRepository pacientes;
    private final VinculoCuidadoRepository vinculos;
    private final MedicamentoRepository medicamentos;
    private final PosologiaRepository posologias;
    private final EstoqueRepository estoques;
    private final MovimentacaoEstoqueRepository movimentacoes;

    public Cenario(UsuarioRepository usuarios, PacienteRepository pacientes, VinculoCuidadoRepository vinculos,
                   MedicamentoRepository medicamentos, PosologiaRepository posologias, EstoqueRepository estoques,
                   MovimentacaoEstoqueRepository movimentacoes) {
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.vinculos = vinculos;
        this.medicamentos = medicamentos;
        this.posologias = posologias;
        this.estoques = estoques;
        this.movimentacoes = movimentacoes;
    }

    public Usuario usuario(String nome, String email) {
        return usuarios.save(new Usuario(nome, email, "{noop}senha-123"));
    }

    /** Paciente com {@code responsavel} já vinculado como RESPONSAVEL ativo. */
    public Paciente paciente(String nome, Usuario responsavel) {
        Paciente p = pacientes.save(new Paciente(nome, null));
        vinculos.save(VinculoCuidado.responsavel(responsavel, p, Instant.parse("2026-01-01T00:00:00Z")));
        return p;
    }

    /** Vínculo ativo (convite já aceito) com as permissões dadas. */
    public VinculoCuidado vinculo(Usuario usuario, Paciente paciente, PapelVinculo papel,
                                  boolean podeRegistrarDose, boolean recebeAlertas) {
        VinculoCuidado v = VinculoCuidado.convite(usuario, paciente, papel, null, false);
        v.aceitar(Instant.parse("2026-01-01T00:00:00Z"));
        v.alterarPermissoes(false, podeRegistrarDose, recebeAlertas);
        return vinculos.save(v);
    }

    public Medicamento medicamento(Paciente paciente, String nome) {
        return medicamentos.save(new Medicamento(paciente, nome, UnidadeMedida.COMPRIMIDO));
    }

    public Posologia horarios(Medicamento med, LocalDate inicio, LocalTime... horarios) {
        return posologias.save(Posologia.horariosFixos(med, BigDecimal.ONE, List.of(horarios), inicio, null, SP));
    }

    public Estoque estoque(Medicamento med, int quantidade, Usuario quem) {
        Estoque e = estoques.save(new Estoque(med));
        if (quantidade > 0) {
            movimentacoes.save(MovimentacaoEstoque.entrada(e, BigDecimal.valueOf(quantidade), quem, "teste"));
        }
        return e;
    }

    /** Instante a partir de data e hora no relógio de São Paulo. */
    public static Instant sp(int ano, int mes, int dia, int hora, int minuto) {
        return LocalDateTime.of(ano, mes, dia, hora, minuto).atZone(SP).toInstant();
    }
}
