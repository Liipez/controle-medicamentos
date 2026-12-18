package br.com.controlemedicamentos.posologia;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PosologiaRepository extends JpaRepository<Posologia, UUID> {

    /** Para o job da janela deslizante: posologias ativas cujas doses ainda não cobrem até {@code limite}. */
    @Query("""
            select p from Posologia p
            where p.ativa = true
              and (p.dosesGeradasAte is null or p.dosesGeradasAte < :limite)
            """)
    List<Posologia> findPrecisandoGerarDosesAte(@Param("limite") Instant limite);

    List<Posologia> findByMedicamentoIdAndAtivaTrue(UUID medicamentoId);

    List<Posologia> findByMedicamentoIdOrderByAtivaDescDataInicioDesc(UUID medicamentoId);
}
