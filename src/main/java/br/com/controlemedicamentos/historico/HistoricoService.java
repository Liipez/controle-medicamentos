package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Grava (na transação de quem chama) e lê o histórico do paciente. */
@Service
public class HistoricoService {

    static final int POR_PAGINA = 50;

    private final EventoPacienteRepository eventos;
    private final AcessoPacienteService acesso;
    private final UsuarioRepository usuarios;

    public HistoricoService(EventoPacienteRepository eventos, AcessoPacienteService acesso, UsuarioRepository usuarios) {
        this.eventos = eventos;
        this.acesso = acesso;
        this.usuarios = usuarios;
    }

    /** O mesmo, para quem só tem o id de quem fez (o usuário logado). */
    @Transactional
    public void registrar(Paciente paciente, TipoEvento tipo, UUID autorId, DetalheEvento detalhe, Instant quando) {
        registrar(paciente, tipo, usuarios.getReferenceById(autorId), detalhe, quando);
    }

    /** @param autor quem fez; nulo quando foi o próprio sistema (dose não marcada) */
    @Transactional
    public void registrar(Paciente paciente, TipoEvento tipo, Usuario autor, DetalheEvento detalhe, Instant quando) {
        eventos.save(new EventoPaciente(paciente, tipo, autor, detalhe, quando));
    }

    @Transactional(readOnly = true)
    public HistoricoResponse listar(UUID usuarioId, UUID pacienteId, UUID antesDe) {
        Paciente paciente = acesso.exigirAcesso(usuarioId, pacienteId).getPaciente();
        ZoneId fuso = paciente.getFusoHorario();
        List<EventoPaciente> pagina = antesDe == null
                ? eventos.maisRecentes(pacienteId, POR_PAGINA + 1)
                : eventos.antesDe(pacienteId, antesDe, POR_PAGINA + 1);
        boolean temMais = pagina.size() > POR_PAGINA;
        List<EventoResponse> itens = pagina.stream().limit(POR_PAGINA).map(e -> {
            var local = e.getQuando().atZone(fuso);
            String autor = e.getAutor() == null ? null : e.getAutor().getNome();
            return new EventoResponse(e.getId(), local.toOffsetDateTime(), local.toLocalDate(),
                    FrasesEvento.frase(e.getTipo(), autor, e.detalhe(), fuso));
        }).toList();
        return new HistoricoResponse(itens, temMais);
    }
}
