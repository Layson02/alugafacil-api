package com.alugafacil.api.dto;

import com.alugafacil.api.entity.Devolucao;
import com.alugafacil.api.entity.StatusReserva;
import java.time.LocalDateTime;

public record DevolucaoResponse(
		Long id,
		Long reservaId,
		StatusReserva statusReserva,
		LocalDateTime dataDevolucao,
		String observacao
) {

	public static DevolucaoResponse fromEntity(Devolucao devolucao) {
		return new DevolucaoResponse(
				devolucao.getId(),
				devolucao.getReserva().getId(),
				devolucao.getReserva().getStatus(),
				devolucao.getDataDevolucao(),
				devolucao.getObservacao()
		);
	}
}
