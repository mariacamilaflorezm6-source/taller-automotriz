package com.uts.taller.repository;

import com.uts.taller.domain.EvidenciaFotografica;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Solo consulta y alta: las evidencias no se modifican ni se eliminan (RN-03). */
public interface EvidenciaFotograficaRepository extends JpaRepository<EvidenciaFotografica, Long> {

    Optional<EvidenciaFotografica> findByCodigo(String codigo);
}
