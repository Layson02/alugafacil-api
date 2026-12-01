package com.alugafacil.api.controller;

import com.alugafacil.api.dto.RetiradaRequest;
import com.alugafacil.api.dto.RetiradaResponse;
import com.alugafacil.api.service.RetiradaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequiredArgsConstructor
public class RetiradaController {

	private final RetiradaService retiradaService;

	@PostMapping("/reservas/{reservaId}/retirada")
	public ResponseEntity<RetiradaResponse> registrar(
			@PathVariable("reservaId") Long reservaId,
			@Valid @RequestBody(required = false) RetiradaRequest request
	) {
		RetiradaResponse response = retiradaService.registrar(reservaId, request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.build()
				.toUri();
		return ResponseEntity.created(location).body(response);
	}

	@GetMapping("/reservas/{reservaId}/retirada")
	public ResponseEntity<RetiradaResponse> buscarPorReservaId(@PathVariable("reservaId") Long reservaId) {
		return ResponseEntity.ok(retiradaService.buscarPorReservaId(reservaId));
	}

	@GetMapping("/retiradas")
	public ResponseEntity<List<RetiradaResponse>> listar() {
		return ResponseEntity.ok(retiradaService.listar());
	}
}
