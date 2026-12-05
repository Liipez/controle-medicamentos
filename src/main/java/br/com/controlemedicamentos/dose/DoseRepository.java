package br.com.controlemedicamentos.dose;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DoseRepository extends JpaRepository<Dose, UUID> {

    /**
     * Geração idempotente: se a dose (posologia, horário) já existe, não faz nada.
     * Rodar o job duas vezes nunca duplica dose.
     *
     * @return 1 se inseriu, 0 se já existia
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO dose (id, posologia_id, paciente_id, agendada_para, quantidade, status, versao, criado_em, atualizado_em)
            VALUES (gen_random_uuid(), CAST(:posologiaId AS uuid), CAST(:pacienteId AS uuid), :agendadaPara, :quantidade, 'PENDENTE', 0, now(), now())
            ON CONFLICT (posologia_id, agendada_para) DO NOTHING
            """)
    int inserirSeNaoExistir(@Param("posologiaId") UUID posologiaId,
                            @Param("pacienteId") UUID pacienteId,
                            @Param("agendadaPara") Instant agendadaPara,
                            @Param("quantidade") BigDecimal quantidade);

    /** Pendentes até {@code limite}: base dos jobs de lembrete e de dose perdida. */
    @Query("""
            select d from Dose d join fetch d.posologia
            where d.status = br.com.controlemedicamentos.dose.StatusDose.PENDENTE
              and d.agendadaPara <= :limite
            order by d.agendadaPara
            """)
    List<Dose> findPendentesAte(@Param("limite") Instant limite);

    /** Pendentes com horário no intervalo (de, ate]: base dos lembretes. */
    @Query("""
            select d from Dose d
              join fetch d.posologia p
              join fetch p.medicamento
              join fetch d.paciente
            where d.status = br.com.controlemedicamentos.dose.StatusDose.PENDENTE
              and d.agendadaPara > :de and d.agendadaPara <= :ate
            order by d.agendadaPara
            """)
    List<Dose> findPendentesEntre(@Param("de") Instant de, @Param("ate") Instant ate);

    /** Próximas doses pendentes de uma posologia (para mostrar logo após cadastrar). */
    List<Dose> findTop5ByPosologiaIdAndStatusAndAgendadaParaGreaterThanEqualOrderByAgendadaPara(
            UUID posologiaId, StatusDose status, Instant aPartirDe);

    /** Ao encerrar uma posologia, as doses futuras ainda não registradas deixam de existir. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Dose d
            where d.posologia.id = :posologiaId
              and d.status = br.com.controlemedicamentos.dose.StatusDose.PENDENTE
              and d.agendadaPara > :agora
            """)
    int excluirPendentesFuturas(@Param("posologiaId") UUID posologiaId, @Param("agora") Instant agora);

    /** Doses de um paciente num período, com posologia e medicamento (relatório). */
    @Query("""
            select d from Dose d
              join fetch d.posologia p
              join fetch p.medicamento
            where d.paciente.id = :pacienteId
              and d.agendadaPara >= :de and d.agendadaPara < :ate
            order by d.agendadaPara
            """)
    List<Dose> findDoPacienteNoPeriodo(@Param("pacienteId") UUID pacienteId,
                                       @Param("de") Instant de, @Param("ate") Instant ate);

    /** Histórico / painel de adesão. */
    List<Dose> findByPacienteIdAndAgendadaParaBetweenOrderByAgendadaPara(UUID pacienteId, Instant de, Instant ate);

    /** Todas as doses do paciente, com o medicamento (exportação de dados). */
    @Query("""
            select d from Dose d
              join fetch d.posologia p
              join fetch p.medicamento
            where d.paciente.id = :pacienteId
            order by d.agendadaPara
            """)
    List<Dose> findTodasDoPaciente(@Param("pacienteId") UUID pacienteId);
}
