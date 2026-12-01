package com.alugafacil.api.repository;

import com.alugafacil.api.entity.Devolucao;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DevolucaoRepository extends JpaRepository<Devolucao, Long> {

	@EntityGraph(attributePaths = "reserva")
	Optional<Devolucao> findByReservaId(Long reservaId);

	@EntityGraph(attributePaths = "reserva")
	@Override
	List<Devolucao> findAll(Sort sort);

	boolean existsByReservaId(Long reservaId);
}
