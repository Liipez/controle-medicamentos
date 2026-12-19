package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * O "porteiro" para rotas que recebem o ID de um medicamento: descobre de qual paciente
 * ele é e pergunta ao {@link AcessoPacienteService}. Sem acesso, a resposta é sempre
 * "Medicamento não encontrado" (404), para não revelar que o ID existe.
 */
@Component
public class AcessoMedicamento {

    private final MedicamentoRepository medicamentos;
    private final AcessoPacienteService acesso;

    public AcessoMedicamento(MedicamentoRepository medicamentos, AcessoPacienteService acesso) {
        this.medicamentos = medicamentos;
        this.acesso = acesso;
    }

    public Medicamento exigirAcesso(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = buscar(medicamentoId);
        try {
            acesso.exigirAcesso(usuarioId, med.getPaciente().getId());
        } catch (RecursoNaoEncontradoException e) {
            throw naoEncontrado();
        }
        return med;
    }

    /** Também exige a permissão de editar (403 se tem vínculo mas não pode). */
    public Medicamento exigirEdicao(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = exigirAcesso(usuarioId, medicamentoId);
        acesso.exigirEdicao(usuarioId, med.getPaciente().getId());
        return med;
    }

    private Medicamento buscar(UUID medicamentoId) {
        return medicamentos.findById(medicamentoId).orElseThrow(AcessoMedicamento::naoEncontrado);
    }

    private static RecursoNaoEncontradoException naoEncontrado() {
        return new RecursoNaoEncontradoException("Medicamento não encontrado");
    }
}
