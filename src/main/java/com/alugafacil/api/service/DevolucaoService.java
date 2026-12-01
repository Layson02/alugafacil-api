package com.alugafacil.api.service;

import com.alugafacil.api.dto.DevolucaoRequest;
import com.alugafacil.api.dto.DevolucaoResponse;
import com.alugafacil.api.entity.Devolucao;
import com.alugafacil.api.entity.Reserva;
import com.alugafacil.api.entity.Retirada;
import com.alugafacil.api.entity.StatusReserva;
import com.alugafacil.api.exception.ConflictException;
import com.alugafacil.api.exception.ResourceNotFoundException;
import com.alugafacil.api.repository.DevolucaoRepository;
import com.alugafacil.api.repository.ReservaRepository;
import com.alugafacil.api.repository.RetiradaRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DevolucaoService {

	private final DevolucaoRepository devolucaoRepository;
	private final RetiradaRepository retiradaRepository;
	private final ReservaRepository reservaRepository;

	@Transactional
	public DevolucaoResponse registrar(Long reservaId, DevolucaoRequest request) {
		Reserva reserva = reservaRepository.buscarPorIdComLock(reservaId)
				.orElseThrow(() -> new ResourceNotFoundException(
						"Reserva não encontrada com o id: " + reservaId));

		if (devolucaoRepository.existsByReservaId(reservaId) || reserva.getStatus() == StatusReserva.DEVOLVIDA) {
			throw new ConflictException("Já existe devolução registrada para a reserva: " + reservaId);
		}
		if (reserva.getStatus() == StatusReserva.CANCELADA) {
			throw new ConflictException("Não é possível registrar devolução para uma reserva cancelada");
		}
		if (reserva.getStatus() != StatusReserva.RETIRADA) {
			throw new ConflictException("A reserva precisa estar com status RETIRADA para registrar devolução");
		}

		Retirada retirada = retiradaRepository.findByReservaId(reservaId)
				.orElseThrow(() -> new ConflictException(
						"Não é possível registrar devolução sem uma retirada registrada"));

		LocalDateTime dataDevolucao = (request != null && request.dataDevolucao() != null)
				? request.dataDevolucao()
				: LocalDateTime.now();
		String observacao = normalizarObservacao(request != null ? request.observacao() : null);

		if (request != null && request.dataDevolucao() != null && dataDevolucao.isBefore(retirada.getDataRetirada())) {
			throw new ConflictException("A data de devolução não pode ser anterior à data de retirada");
		}

		reserva.marcarComoDevolvida();
		reservaRepository.saveAndFlush(reserva);

		Devolucao devolucao = Devolucao.builder()
				.reserva(reserva)
				.dataDevolucao(dataDevolucao)
				.observacao(observacao)
				.build();

		Devolucao salva = devolucaoRepository.saveAndFlush(devolucao);
		return DevolucaoResponse.fromEntity(salva);
	}

	@Transactional(readOnly = true)
	public DevolucaoResponse buscarPorReservaId(Long reservaId) {
		if (!reservaRepository.existsById(reservaId)) {
			throw new ResourceNotFoundException("Reserva não encontrada com o id: " + reservaId);
		}

		Devolucao devolucao = devolucaoRepository.findByReservaId(reservaId)
				.orElseThrow(() -> new ResourceNotFoundException(
						"Devolução não encontrada para a reserva: " + reservaId));

		return DevolucaoResponse.fromEntity(devolucao);
	}

	@Transactional(readOnly = true)
	public List<DevolucaoResponse> listar() {
		return devolucaoRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
				.map(DevolucaoResponse::fromEntity)
				.toList();
	}

	private String normalizarObservacao(String observacao) {
		if (observacao == null || observacao.isBlank()) {
			return null;
		}
		return observacao.trim();
	}
}
