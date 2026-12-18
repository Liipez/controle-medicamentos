package br.com.controlemedicamentos.notificacao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificacaoRepository extends JpaRepository<Notificacao, UUID> {

    /**
     * Reserva o envio. Se a chave já existe (job rodou de novo, instância reiniciou),
     * não insere e retorna 0: quem chamou NÃO deve enviar.
     *
     * <p>Os CAST evitam que um UUID nulo seja enviado como bytea pelo driver.
     *
     * @return 1 se reservou (pode enviar), 0 se já existia
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO notificacao (id, chave_idempotencia, tipo, canal, destinatario_id, dose_id, medicamento_id,
                                     status, tentativas, criada_em)
            VALUES (gen_random_uuid(), :chave, :tipo, :canal, CAST(:destinatarioId AS uuid),
                    CAST(:doseId AS uuid), CAST(:medicamentoId AS uuid),
                    'PENDENTE', 0, now())
            ON CONFLICT (chave_idempotencia) DO NOTHING
            """)
    int inserirSeNaoExistir(@Param("chave") String chave,
                            @Param("tipo") String tipo,
                            @Param("canal") String canal,
                            @Param("destinatarioId") UUID destinatarioId,
                            @Param("doseId") UUID doseId,
                            @Param("medicamentoId") UUID medicamentoId);

    Optional<Notificacao> findByChaveIdempotencia(String chave);

    List<Notificacao> findTop50ByStatusInAndTentativasLessThanOrderByCriadaEm(List<StatusNotificacao> status, int tentativas);

    List<Notificacao> findByDestinatarioIdOrderByCriadaEm(UUID destinatarioId);
}
