package com.alugafacil.api.repository;

import com.alugafacil.api.entity.Item;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemRepository extends JpaRepository<Item, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Item i where i.id in :ids order by i.id")
	List<Item> buscarPorIdsComLock(@Param("ids") Collection<Long> ids);

	List<Item> findByAtivoTrue();

	List<Item> findByNomeContainingIgnoreCase(String nome);

	List<Item> findByNomeContainingIgnoreCaseAndAtivoTrue(String nome);

	List<Item> findByCategoriaIgnoreCase(String categoria);

	List<Item> findByCategoriaIgnoreCaseAndAtivoTrue(String categoria);
}
