package com.alugafacil.api.service;

import com.alugafacil.api.dto.RetiradaRequest;
import com.alugafacil.api.dto.RetiradaResponse;
import com.alugafacil.api.entity.Reserva;
import com.alugafacil.api.entity.Retirada;
import com.alugafacil.api.entity.StatusReserva;
import com.alugafacil.api.exception.ConflictException;
import com.alugafacil.api.exception.ResourceNotFoundException;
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
public class RetiradaService {

	private final RetiradaRepository retiradaRepository;
	private final ReservaRepository reservaRepository;

	@Transactional
	public RetiradaResponse registrar(Long reservaId, RetiradaRequest request) {
		Reserva reserva = reservaRepository.buscarPorIdComLock(reservaId)
				.orElseThrow(() -> new ResourceNotFoundException(
						"Reserva não encontrada com o id: " + reservaId));

		if (retiradaRepository.existsByReservaId(reservaId) || reserva.getStatus() == StatusReserva.RETIRADA) {
			throw new ConflictException("Já existe retirada registrada para a reserva: " + reservaId);
		}
		if (reserva.getStatus() == StatusReserva.CANCELADA) {
			throw new ConflictException("Não é possível registrar retirada para uma reserva cancelada");
		}
		if (reserva.getStatus() == StatusReserva.DEVOLVIDA) {
			throw new ConflictException("Não é possível registrar retirada para uma reserva já devolvida");
		}

		LocalDateTime dataRetirada = (request != null && request.dataRetirada() != null)
				? request.dataRetirada()
				: LocalDateTime.now();
		String observacao = normalizarObservacao(request != null ? request.observacao() : null);

		reserva.marcarComoRetirada();
		reservaRepository.saveAndFlush(reserva);

		Retirada retirada = Retirada.builder()
				.reserva(reserva)
				.dataRetirada(dataRetirada)
				.observacao(observacao)
				.build();

		Retirada salva = retiradaRepository.saveAndFlush(retirada);
		return RetiradaResponse.fromEntity(salva);
	}

	@Transactional(readOnly = true)
	public RetiradaResponse buscarPorReservaId(Long reservaId) {
		if (!reservaRepository.existsById(reservaId)) {
			throw new ResourceNotFoundException("Reserva não encontrada com o id: " + reservaId);
		}

		Retirada retirada = retiradaRepository.findByReservaId(reservaId)
				.orElseThrow(() -> new ResourceNotFoundException(
						"Retirada não encontrada para a reserva: " + reservaId));

		return RetiradaResponse.fromEntity(retirada);
	}

	@Transactional(readOnly = true)
	public List<RetiradaResponse> listar() {
		return retiradaRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
				.map(RetiradaResponse::fromEntity)
				.toList();
	}

	private String normalizarObservacao(String observacao) {
		if (observacao == null || observacao.isBlank()) {
			return null;
		}
		return observacao.trim();
	}
}
