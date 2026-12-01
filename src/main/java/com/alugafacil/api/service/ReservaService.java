package com.alugafacil.api.service;

import com.alugafacil.api.dto.ReservaItemRequest;
import com.alugafacil.api.dto.ReservaRequest;
import com.alugafacil.api.dto.ReservaResponse;
import com.alugafacil.api.entity.Cliente;
import com.alugafacil.api.entity.Item;
import com.alugafacil.api.entity.Reserva;
import com.alugafacil.api.entity.ReservaItem;
import com.alugafacil.api.entity.StatusReserva;
import com.alugafacil.api.exception.ConflictException;
import com.alugafacil.api.exception.ResourceNotFoundException;
import com.alugafacil.api.repository.ClienteRepository;
import com.alugafacil.api.repository.DevolucaoRepository;
import com.alugafacil.api.repository.ItemRepository;
import com.alugafacil.api.repository.ReservaItemRepository;
import com.alugafacil.api.repository.ReservaRepository;
import com.alugafacil.api.repository.RetiradaRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservaService {

	private final ReservaRepository reservaRepository;
	private final ReservaItemRepository reservaItemRepository;
	private final ClienteRepository clienteRepository;
	private final ItemRepository itemRepository;
	private final RetiradaRepository retiradaRepository;
	private final DevolucaoRepository devolucaoRepository;

	@Transactional
	public ReservaResponse criar(ReservaRequest request) {
		Cliente cliente = clienteRepository.findById(request.clienteId())
				.orElseThrow(() -> new ResourceNotFoundException(
						"Cliente não encontrado com o id: " + request.clienteId()));

		List<Long> itemIds = request.itens().stream()
				.map(ReservaItemRequest::itemId)
				.distinct()
				.sorted()
				.toList();

		Map<Long, Item> itensPorId = itemRepository.buscarPorIdsComLock(itemIds).stream()
				.collect(Collectors.toMap(Item::getId, Function.identity()));

		for (Long itemId : itemIds) {
			if (!itensPorId.containsKey(itemId)) {
				throw new ResourceNotFoundException("Item não encontrado com o id: " + itemId);
			}
		}

		Map<Long, Long> quantidadesReservadas = reservaItemRepository
				.somarQuantidadesReservadasNoPeriodo(
						itemIds,
						request.dataInicio(),
						request.dataFim(),
						List.of(StatusReserva.CANCELADA, StatusReserva.DEVOLVIDA))
				.stream()
				.collect(Collectors.toMap(
						ReservaItemRepository.QuantidadeReservada::getItemId,
						ReservaItemRepository.QuantidadeReservada::getQuantidade));

		Reserva reserva = Reserva.builder()
				.cliente(cliente)
				.dataInicio(request.dataInicio())
				.dataFim(request.dataFim())
				.build();

		for (ReservaItemRequest itemRequest : request.itens()) {
			Item item = itensPorId.get(itemRequest.itemId());

			if (!Boolean.TRUE.equals(item.getAtivo())) {
				throw new ConflictException("O item " + item.getId() + " não está ativo para reserva");
			}

			long quantidadeReservada = quantidadesReservadas.getOrDefault(item.getId(), 0L);
			int quantidadeSolicitada = itemRequest.quantidade();
			long quantidadeTotal = item.getQuantidadeTotal();

			if (quantidadeReservada + quantidadeSolicitada > quantidadeTotal) {
				long disponivel = Math.max(0L, quantidadeTotal - quantidadeReservada);
				throw new ConflictException(String.format(
						"Não há disponibilidade para o item '%s' no período solicitado "
								+ "(disponível: %d, solicitado: %d)",
						item.getNome(), disponivel, quantidadeSolicitada));
			}

			ReservaItem reservaItem = ReservaItem.builder()
					.item(item)
					.quantidade(quantidadeSolicitada)
					.build();

			reserva.adicionarItem(reservaItem);
		}

		Reserva salva = reservaRepository.saveAndFlush(reserva);
		return ReservaResponse.fromEntity(salva);
	}

	@Transactional(readOnly = true)
	public List<ReservaResponse> listar() {
		List<Reserva> reservas = reservaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));

		return reservas.stream()
				.map(ReservaResponse::fromEntity)
				.toList();
	}

	@Transactional(readOnly = true)
	public ReservaResponse buscarPorId(Long id) {
		Reserva reserva = reservaRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Reserva não encontrada com o id: " + id));
		return ReservaResponse.fromEntity(reserva);
	}

	@Transactional
	public ReservaResponse cancelar(Long id) {
		Reserva reserva = buscarEntidadePorIdComLock(id);

		if (reserva.getStatus() == StatusReserva.CANCELADA) {
			throw new ConflictException("A reserva já está cancelada");
		}
		if (reserva.getStatus() == StatusReserva.RETIRADA) {
			throw new ConflictException("Não é possível cancelar uma reserva que já foi retirada");
		}
		if (reserva.getStatus() == StatusReserva.DEVOLVIDA) {
			throw new ConflictException("Não é possível cancelar uma reserva que já foi devolvida");
		}

		reserva.cancelar();
		Reserva atualizada = reservaRepository.saveAndFlush(reserva);
		return ReservaResponse.fromEntity(atualizada);
	}

	@Transactional
	public void remover(Long id) {
		Reserva reserva = buscarEntidadePorIdComLock(id);

		if (reserva.getStatus() == StatusReserva.RETIRADA
				|| reserva.getStatus() == StatusReserva.DEVOLVIDA
				|| retiradaRepository.existsByReservaId(id)
				|| devolucaoRepository.existsByReservaId(id)) {
			throw new ConflictException(
					"Não é possível remover uma reserva que já possui retirada ou devolução registrada");
		}

		reservaRepository.delete(reserva);
		reservaRepository.flush();
	}

	private Reserva buscarEntidadePorIdComLock(Long id) {
		return reservaRepository.buscarPorIdComLock(id)
				.orElseThrow(() -> new ResourceNotFoundException("Reserva não encontrada com o id: " + id));
	}
}
