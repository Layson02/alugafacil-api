package com.alugafacil.api.dto;

import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record RetiradaRequest(
		LocalDateTime dataRetirada,

		@Size(max = 500, message = "A observação deve ter no máximo 500 caracteres")
		String observacao
) {
}
