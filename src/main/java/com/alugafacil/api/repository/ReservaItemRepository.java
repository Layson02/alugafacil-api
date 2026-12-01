package com.alugafacil.api.repository;

import com.alugafacil.api.entity.ReservaItem;
import com.alugafacil.api.entity.StatusReserva;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservaItemRepository extends JpaRepository<ReservaItem, Long> {

	@Query("""
			select ri.item.id as itemId, sum(ri.quantidade) as quantidade
			from ReservaItem ri
			where ri.item.id in :itemIds
			  and ri.reserva.dataInicio <= :dataFim
			  and ri.reserva.dataFim >= :dataInicio
			  and ri.reserva.status not in :statusesIgnorados
			group by ri.item.id
			""")
	List<QuantidadeReservada> somarQuantidadesReservadasNoPeriodo(
			@Param("itemIds") Collection<Long> itemIds,
			@Param("dataInicio") LocalDate dataInicio,
			@Param("dataFim") LocalDate dataFim,
			@Param("statusesIgnorados") Collection<StatusReserva> statusesIgnorados);

	interface QuantidadeReservada {

		Long getItemId();

		Long getQuantidade();
	}
}
