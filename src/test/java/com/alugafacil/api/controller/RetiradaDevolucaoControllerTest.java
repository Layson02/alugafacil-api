package com.alugafacil.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.alugafacil.api.dto.DevolucaoRequest;
import com.alugafacil.api.dto.ReservaItemRequest;
import com.alugafacil.api.dto.ReservaRequest;
import com.alugafacil.api.dto.RetiradaRequest;
import com.alugafacil.api.entity.Cliente;
import com.alugafacil.api.entity.Item;
import com.alugafacil.api.entity.Reserva;
import com.alugafacil.api.entity.ReservaItem;
import com.alugafacil.api.entity.StatusReserva;
import com.alugafacil.api.repository.ClienteRepository;
import com.alugafacil.api.repository.DevolucaoRepository;
import com.alugafacil.api.repository.ItemRepository;
import com.alugafacil.api.repository.ReservaRepository;
import com.alugafacil.api.repository.RetiradaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RetiradaDevolucaoControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ReservaRepository reservaRepository;

	@Autowired
	private RetiradaRepository retiradaRepository;

	@Autowired
	private DevolucaoRepository devolucaoRepository;

	@Autowired
	private ClienteRepository clienteRepository;

	@Autowired
	private ItemRepository itemRepository;

	@Test
	void deveRegistrarRetiradaComObservacaoEAtualizarStatusDaReserva() throws Exception {
		Reserva reserva = criarReserva(StatusReserva.PENDENTE, 2);
		RetiradaRequest request = new RetiradaRequest(null, "  Equipamento conferido na saída  ");

		MvcResult result = mockMvc.perform(post("/reservas/{reservaId}/retirada", reserva.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.reservaId").value(reserva.getId()))
				.andExpect(jsonPath("$.statusReserva").value("RETIRADA"))
				.andExpect(jsonPath("$.dataRetirada").isNotEmpty())
				.andExpect(jsonPath("$.observacao").value("Equipamento conferido na saída"))
				.andReturn();

		assertThat(result.getResponse().getHeader("Location")).endsWith("/reservas/" + reserva.getId() + "/retirada");
		assertThat(reservaRepository.findById(reserva.getId()).orElseThrow().getStatus())
				.isEqualTo(StatusReserva.RETIRADA);
		assertThat(retiradaRepository.existsByReservaId(reserva.getId())).isTrue();
	}

	@Test
	void deveRegistrarRetiradaSemCorpoEComDataExplicitaEmReservaConfirmada() throws Exception {
		Reserva semCorpo = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva confirmada = criarReserva(StatusReserva.CONFIRMADA, 1);
		LocalDateTime dataExplicita = LocalDateTime.of(2026, 12, 1, 9, 30, 0);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", semCorpo.getId()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reservaId").value(semCorpo.getId()))
				.andExpect(jsonPath("$.statusReserva").value("RETIRADA"))
				.andExpect(jsonPath("$.dataRetirada").isNotEmpty())
				.andExpect(jsonPath("$.observacao").doesNotExist());

		RetiradaRequest request = new RetiradaRequest(dataExplicita, null);
		mockMvc.perform(post("/reservas/{reservaId}/retirada", confirmada.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reservaId").value(confirmada.getId()))
				.andExpect(jsonPath("$.statusReserva").value("RETIRADA"))
				.andExpect(jsonPath("$.dataRetirada").value("2026-12-01T09:30:00"));
	}

	@Test
	void deveRetornar409ParaRetiradaDuplicadaReservaCanceladaOuJaDevolvida() throws Exception {
		Reserva pendente = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva cancelada = criarReserva(StatusReserva.CANCELADA, 1);
		Reserva devolvida = criarReserva(StatusReserva.DEVOLVIDA, 1);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", pendente.getId()))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/retirada", pendente.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(post("/reservas/{reservaId}/retirada", cancelada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(post("/reservas/{reservaId}/retirada", devolvida.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void deveRetornar404E400NosCasosInvalidosDeRetirada() throws Exception {
		Reserva reserva = criarReserva(StatusReserva.PENDENTE, 1);
		String observacaoLonga = "x".repeat(501);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(post("/reservas/{reservaId}/retirada", reserva.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new RetiradaRequest(null, observacaoLonga))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem("observacao")));
	}

	@Test
	void deveConsultarRetiradaPorReservaEListarRetiradas() throws Exception {
		Reserva primeira = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva segunda = criarReserva(StatusReserva.CONFIRMADA, 1);
		Reserva semRetirada = criarReserva(StatusReserva.PENDENTE, 1);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", primeira.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new RetiradaRequest(null, "Retirada 1"))))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/retirada", segunda.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new RetiradaRequest(null, "Retirada 2"))))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/reservas/{reservaId}/retirada", primeira.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reservaId").value(primeira.getId()))
				.andExpect(jsonPath("$.observacao").value("Retirada 1"));

		mockMvc.perform(get("/retiradas"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].reservaId").value(primeira.getId()))
				.andExpect(jsonPath("$[1].reservaId").value(segunda.getId()));

		mockMvc.perform(get("/reservas/{reservaId}/retirada", semRetirada.getId()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(get("/reservas/{reservaId}/retirada", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void deveRegistrarDevolucaoAposRetiradaELiberarDisponibilidade() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 5);
		Reserva reserva = salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 5,
				StatusReserva.PENDENTE);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", reserva.getId()))
				.andExpect(status().isCreated());

		DevolucaoRequest request = new DevolucaoRequest(null, "  Devolvido sem avarias  ");
		MvcResult result = mockMvc.perform(post("/reservas/{reservaId}/devolucao", reserva.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.reservaId").value(reserva.getId()))
				.andExpect(jsonPath("$.statusReserva").value("DEVOLVIDA"))
				.andExpect(jsonPath("$.dataDevolucao").isNotEmpty())
				.andExpect(jsonPath("$.observacao").value("Devolvido sem avarias"))
				.andReturn();

		assertThat(result.getResponse().getHeader("Location")).endsWith("/reservas/" + reserva.getId() + "/devolucao");
		assertThat(reservaRepository.findById(reserva.getId()).orElseThrow().getStatus())
				.isEqualTo(StatusReserva.DEVOLVIDA);
		assertThat(devolucaoRepository.existsByReservaId(reserva.getId())).isTrue();

		ReservaRequest novaReserva = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 2),
				LocalDate.of(2026, 12, 4),
				List.of(new ReservaItemRequest(item.getId(), 5))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(novaReserva)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDENTE"));
	}

	@Test
	void deveRegistrarDevolucaoSemCorpo() throws Exception {
		Reserva reserva = criarReserva(StatusReserva.PENDENTE, 1);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", reserva.getId()))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", reserva.getId()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reservaId").value(reserva.getId()))
				.andExpect(jsonPath("$.statusReserva").value("DEVOLVIDA"))
				.andExpect(jsonPath("$.dataDevolucao").isNotEmpty())
				.andExpect(jsonPath("$.observacao").doesNotExist());
	}

	@Test
	void deveRetornar409ParaDevolucaoSemRetiradaCanceladaDuplicadaOuDataAnteriorARetirada() throws Exception {
		Reserva pendente = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva confirmada = criarReserva(StatusReserva.CONFIRMADA, 1);
		Reserva cancelada = criarReserva(StatusReserva.CANCELADA, 1);
		Reserva retirada = criarReserva(StatusReserva.PENDENTE, 1);
		LocalDateTime dataRetirada = LocalDateTime.of(2026, 12, 5, 14, 0, 0);

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", pendente.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", confirmada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", cancelada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(post("/reservas/{reservaId}/retirada", retirada.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new RetiradaRequest(dataRetirada, null))))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", retirada.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(
								new DevolucaoRequest(dataRetirada.minusHours(1), null))))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message", containsString("anterior à data de retirada")));

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", retirada.getId()))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", retirada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void deveRetornar404E400NosCasosInvalidosDeDevolucao() throws Exception {
		Reserva reserva = criarReserva(StatusReserva.PENDENTE, 1);
		String observacaoLonga = "x".repeat(501);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", reserva.getId()))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(post("/reservas/{reservaId}/devolucao", reserva.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new DevolucaoRequest(null, observacaoLonga))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem("observacao")));
	}

	@Test
	void deveConsultarDevolucaoPorReservaEListarDevolucoes() throws Exception {
		Reserva primeira = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva segunda = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva semDevolucao = criarReserva(StatusReserva.PENDENTE, 1);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", primeira.getId()))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/reservas/{reservaId}/devolucao", primeira.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new DevolucaoRequest(null, "Devolução 1"))))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/reservas/{reservaId}/retirada", segunda.getId()))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/reservas/{reservaId}/devolucao", segunda.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(new DevolucaoRequest(null, "Devolução 2"))))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/reservas/{reservaId}/devolucao", primeira.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reservaId").value(primeira.getId()))
				.andExpect(jsonPath("$.observacao").value("Devolução 1"));

		mockMvc.perform(get("/devolucoes"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].reservaId").value(primeira.getId()))
				.andExpect(jsonPath("$[1].reservaId").value(segunda.getId()));

		mockMvc.perform(get("/reservas/{reservaId}/devolucao", semDevolucao.getId()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(get("/reservas/{reservaId}/devolucao", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void deveBloquearRemocaoDeReservaComRetiradaOuDevolucaoRegistrada() throws Exception {
		Reserva comRetirada = criarReserva(StatusReserva.PENDENTE, 1);
		Reserva comDevolucao = criarReserva(StatusReserva.PENDENTE, 1);

		mockMvc.perform(post("/reservas/{reservaId}/retirada", comRetirada.getId()))
				.andExpect(status().isCreated());

		mockMvc.perform(delete("/reservas/{id}", comRetirada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(post("/reservas/{reservaId}/retirada", comDevolucao.getId()))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/reservas/{reservaId}/devolucao", comDevolucao.getId()))
				.andExpect(status().isCreated());

		mockMvc.perform(delete("/reservas/{id}", comDevolucao.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		assertThat(reservaRepository.findById(comRetirada.getId())).isPresent();
		assertThat(reservaRepository.findById(comDevolucao.getId())).isPresent();
	}

	private Reserva criarReserva(StatusReserva status, int quantidade) {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		return salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), quantidade,
				status);
	}

	private Cliente criarCliente() {
		String sufixo = UUID.randomUUID().toString().substring(0, 8);
		return clienteRepository.saveAndFlush(new Cliente(
				"Cliente " + sufixo,
				"doc" + sufixo,
				"8399" + sufixo,
				"cliente." + sufixo + "@teste.com"
		));
	}

	private Item criarItem(String nome, int quantidadeTotal) {
		return itemRepository.saveAndFlush(new Item(
				nome,
				"Descrição de " + nome,
				"Categoria",
				quantidadeTotal
		));
	}

	private Reserva salvarReserva(Cliente cliente, Item item, LocalDate inicio, LocalDate fim, int quantidade,
			StatusReserva status) {
		Reserva reserva = Reserva.builder()
				.cliente(cliente)
				.dataInicio(inicio)
				.dataFim(fim)
				.status(status)
				.build();

		ReservaItem reservaItem = ReservaItem.builder()
				.item(item)
				.quantidade(quantidade)
				.build();

		reserva.adicionarItem(reservaItem);
		return reservaRepository.saveAndFlush(reserva);
	}
}
