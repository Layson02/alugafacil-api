package com.alugafacil.api.dto;

import com.alugafacil.api.entity.Retirada;
import com.alugafacil.api.entity.StatusReserva;
import java.time.LocalDateTime;

public record RetiradaResponse(
		Long id,
		Long reservaId,
		StatusReserva statusReserva,
		LocalDateTime dataRetirada,
		String observacao
) {

	public static RetiradaResponse fromEntity(Retirada retirada) {
		return new RetiradaResponse(
				retirada.getId(),
				retirada.getReserva().getId(),
				retirada.getReserva().getStatus(),
				retirada.getDataRetirada(),
				retirada.getObservacao()
		);
	}
}
