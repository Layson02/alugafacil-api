package com.alugafacil.api.repository;

import com.alugafacil.api.entity.Retirada;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RetiradaRepository extends JpaRepository<Retirada, Long> {

	@EntityGraph(attributePaths = "reserva")
	Optional<Retirada> findByReservaId(Long reservaId);

	@EntityGraph(attributePaths = "reserva")
	@Override
	List<Retirada> findAll(Sort sort);

	boolean existsByReservaId(Long reservaId);
}
