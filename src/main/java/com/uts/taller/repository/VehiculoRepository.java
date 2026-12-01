package com.uts.taller.repository;

import com.uts.taller.domain.Vehiculo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehiculoRepository extends JpaRepository<Vehiculo, Long> {

    boolean existsByPlaca(String placa);

    List<Vehiculo> findAllByOrderByPlacaAsc();
}
