package com.alugafacil.api.controller;

import com.alugafacil.api.dto.DevolucaoRequest;
import com.alugafacil.api.dto.DevolucaoResponse;
import com.alugafacil.api.service.DevolucaoService;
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
public class DevolucaoController {

	private final DevolucaoService devolucaoService;

	@PostMapping("/reservas/{reservaId}/devolucao")
	public ResponseEntity<DevolucaoResponse> registrar(
			@PathVariable("reservaId") Long reservaId,
			@Valid @RequestBody(required = false) DevolucaoRequest request
	) {
		DevolucaoResponse response = devolucaoService.registrar(reservaId, request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.build()
				.toUri();
		return ResponseEntity.created(location).body(response);
	}

	@GetMapping("/reservas/{reservaId}/devolucao")
	public ResponseEntity<DevolucaoResponse> buscarPorReservaId(@PathVariable("reservaId") Long reservaId) {
		return ResponseEntity.ok(devolucaoService.buscarPorReservaId(reservaId));
	}

	@GetMapping("/devolucoes")
	public ResponseEntity<List<DevolucaoResponse>> listar() {
		return ResponseEntity.ok(devolucaoService.listar());
	}
}
