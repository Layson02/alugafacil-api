package com.alugafacil.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.alugafacil.api.dto.ReservaItemRequest;
import com.alugafacil.api.dto.ReservaRequest;
import com.alugafacil.api.entity.Cliente;
import com.alugafacil.api.entity.Item;
import com.alugafacil.api.entity.Reserva;
import com.alugafacil.api.entity.ReservaItem;
import com.alugafacil.api.entity.StatusReserva;
import com.alugafacil.api.repository.ClienteRepository;
import com.alugafacil.api.repository.ItemRepository;
import com.alugafacil.api.repository.ReservaRepository;
import java.time.LocalDate;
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
class ReservaControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ReservaRepository reservaRepository;

	@Autowired
	private ClienteRepository clienteRepository;

	@Autowired
	private ItemRepository itemRepository;

	@Test
	void deveCriarReservaComSucesso() throws Exception {
		Cliente cliente = criarCliente();
		Item betoneira = criarItem("Betoneira", 10);
		Item andaime = criarItem("Andaime", 20);
		LocalDate inicio = LocalDate.now().plusDays(1);
		LocalDate fim = LocalDate.now().plusDays(5);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				inicio,
				fim,
				List.of(
						new ReservaItemRequest(betoneira.getId(), 2),
						new ReservaItemRequest(andaime.getId(), 4)
				)
		);

		MvcResult result = mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.clienteId").value(cliente.getId()))
				.andExpect(jsonPath("$.clienteNome").value(cliente.getNome()))
				.andExpect(jsonPath("$.dataInicio").value(inicio.toString()))
				.andExpect(jsonPath("$.dataFim").value(fim.toString()))
				.andExpect(jsonPath("$.status").value("PENDENTE"))
				.andExpect(jsonPath("$.criadoEm").isNotEmpty())
				.andExpect(jsonPath("$.itens", hasSize(2)))
				.andExpect(jsonPath("$.itens[*].itemId",
						hasItems(betoneira.getId().intValue(), andaime.getId().intValue())))
				.andExpect(jsonPath("$.itens[*].itemNome", hasItems("Betoneira", "Andaime")))
				.andExpect(jsonPath("$.itens[*].quantidade", hasItems(2, 4)))
				.andReturn();

		Long idCriado = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
		assertThat(result.getResponse().getHeader("Location")).endsWith("/reservas/" + idCriado);

		Reserva salva = reservaRepository.findById(idCriado).orElseThrow();
		assertThat(salva.getStatus()).isEqualTo(StatusReserva.PENDENTE);
		assertThat(salva.getCriadoEm()).isNotNull();
		assertThat(salva.getItens()).hasSize(2);
		assertThat(salva.getItens())
				.extracting(reservaItem -> reservaItem.getItem().getNome())
				.containsExactlyInAnyOrder("Betoneira", "Andaime");
	}

	@Test
	void deveRetornar404QuandoClienteNaoExistir() throws Exception {
		Item item = criarItem("Item", 5);

		ReservaRequest request = new ReservaRequest(
				999999L,
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of(new ReservaItemRequest(item.getId(), 1))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message", containsString("999999")));
	}

	@Test
	void deveRetornar404QuandoItemNaoExistir() throws Exception {
		Cliente cliente = criarCliente();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of(new ReservaItemRequest(999999L, 1))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message", containsString("999999")));
	}

	@Test
	void deveRetornar409QuandoItemEstiverInativo() throws Exception {
		Cliente cliente = criarCliente();
		Item item = new Item("Item Inativo", null, "Categoria", 5);
		item.desativar();
		itemRepository.saveAndFlush(item);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of(new ReservaItemRequest(item.getId(), 1))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message", containsString("não está ativo")));
	}

	@Test
	void deveRetornar400QuandoDataFimForMenorQueDataInicio() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Item", 5);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(5),
				LocalDate.now().plusDays(1),
				List.of(new ReservaItemRequest(item.getId(), 1))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem("periodoValido")));
	}

	@Test
	void deveRetornar400QuandoListaDeItensEstiverVazia() throws Exception {
		Cliente cliente = criarCliente();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of()
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem("itens")));
	}

	@Test
	void deveRetornar400QuandoListaDeItensForNula() throws Exception {
		Cliente cliente = criarCliente();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				null
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem("itens")));
	}

	@Test
	void deveRetornar400QuandoQuantidadeForNulaZeroOuNegativa() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Item", 10);
		LocalDate inicio = LocalDate.now().plusDays(1);
		LocalDate fim = LocalDate.now().plusDays(2);

		List<ReservaRequest> invalidos = List.of(
				new ReservaRequest(cliente.getId(), inicio, fim,
						List.of(new ReservaItemRequest(item.getId(), null))),
				new ReservaRequest(cliente.getId(), inicio, fim,
						List.of(new ReservaItemRequest(item.getId(), 0))),
				new ReservaRequest(cliente.getId(), inicio, fim,
						List.of(new ReservaItemRequest(item.getId(), -1)))
		);

		for (ReservaRequest request : invalidos) {
			mockMvc.perform(post("/reservas")
							.contentType(MediaType.APPLICATION_JSON)
							.content(objectMapper.writeValueAsString(request)))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.status").value(400))
					.andExpect(jsonPath("$.fieldErrors[*].field", hasItem(containsString("quantidade"))));
		}
	}

	@Test
	void deveRetornar400QuandoItemIdForNulo() throws Exception {
		Cliente cliente = criarCliente();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of(new ReservaItemRequest(null, 1))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem(containsString("itemId"))));
	}

	@Test
	void deveRetornar400QuandoMesmoItemForInformadoMaisDeUmaVez() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Item", 10);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of(
						new ReservaItemRequest(item.getId(), 1),
						new ReservaItemRequest(item.getId(), 2)
				)
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItem("itensSemDuplicidade")))
				.andExpect(jsonPath("$.fieldErrors[*].message", hasItem(containsString("mesmo item"))));
	}

	@Test
	void deveListarReservasOrdenadasPorId() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Item", 10);

		Reserva primeira = salvarReserva(
				cliente,
				item,
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				1
		);
		Reserva segunda = salvarReserva(
				cliente,
				item,
				LocalDate.now().plusDays(3),
				LocalDate.now().plusDays(4),
				2
		);

		mockMvc.perform(get("/reservas"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].id").value(primeira.getId()))
				.andExpect(jsonPath("$[0].status").value("PENDENTE"))
				.andExpect(jsonPath("$[1].id").value(segunda.getId()))
				.andExpect(jsonPath("$[1].status").value("PENDENTE"));
	}

	@Test
	void deveBuscarReservaPorIdComSucesso() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		LocalDate inicio = LocalDate.now().plusDays(1);
		LocalDate fim = LocalDate.now().plusDays(3);

		Reserva salva = salvarReserva(cliente, item, inicio, fim, 2);

		mockMvc.perform(get("/reservas/{id}", salva.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(salva.getId()))
				.andExpect(jsonPath("$.clienteId").value(cliente.getId()))
				.andExpect(jsonPath("$.clienteNome").value(cliente.getNome()))
				.andExpect(jsonPath("$.dataInicio").value(inicio.toString()))
				.andExpect(jsonPath("$.dataFim").value(fim.toString()))
				.andExpect(jsonPath("$.status").value("PENDENTE"))
				.andExpect(jsonPath("$.criadoEm").isNotEmpty())
				.andExpect(jsonPath("$.itens", hasSize(1)))
				.andExpect(jsonPath("$.itens[0].itemId").value(item.getId()))
				.andExpect(jsonPath("$.itens[0].itemNome").value(item.getNome()))
				.andExpect(jsonPath("$.itens[0].quantidade").value(2));
	}

	@Test
	void naoDevePersistirReservaQuandoAlgumItemForInvalido() throws Exception {
		Cliente cliente = criarCliente();
		Item valido = criarItem("Item Válido", 5);
		long totalAntes = reservaRepository.count();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.now().plusDays(1),
				LocalDate.now().plusDays(2),
				List.of(
						new ReservaItemRequest(valido.getId(), 1),
						new ReservaItemRequest(999999L, 1)
				)
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isNotFound());

		assertThat(reservaRepository.count()).isEqualTo(totalAntes);
	}

	@Test
	void deveAceitarReservaQuandoNaoHouverSobreposicao() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 5);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 6),
				LocalDate.of(2026, 12, 10),
				List.of(new ReservaItemRequest(item.getId(), 5))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDENTE"));
	}

	@Test
	void deveAceitarReservaQuandoSomaNoPeriodoAindaCouber() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 4);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 3),
				LocalDate.of(2026, 12, 7),
				List.of(new ReservaItemRequest(item.getId(), 6))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated());
	}

	@Test
	void deveRetornar409QuandoSomaNoPeriodoUltrapassarTotal() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 4);
		long totalAntes = reservaRepository.count();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 3),
				LocalDate.of(2026, 12, 7),
				List.of(new ReservaItemRequest(item.getId(), 7))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message", containsString("disponibilidade")))
				.andExpect(jsonPath("$.message", containsString("Betoneira")));

		assertThat(reservaRepository.count()).isEqualTo(totalAntes);
	}

	@Test
	void deveSomarTodasAsReservasSobrepostasAoPeriodo() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), 4);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 6), 4);
		long totalAntes = reservaRepository.count();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 2),
				LocalDate.of(2026, 12, 5),
				List.of(new ReservaItemRequest(item.getId(), 3))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		assertThat(reservaRepository.count()).isEqualTo(totalAntes);
	}

	@Test
	void deveRetornar409QuandoQuantidadeSolicitadaForMaiorQueTotalDoItem() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 5);
		long totalAntes = reservaRepository.count();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 1),
				LocalDate.of(2026, 12, 5),
				List.of(new ReservaItemRequest(item.getId(), 6))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message", containsString("disponibilidade")));

		assertThat(reservaRepository.count()).isEqualTo(totalAntes);
	}

	@Test
	void deveAceitarReservaComDatasAdjacentes() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 10);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 6),
				LocalDate.of(2026, 12, 7),
				List.of(new ReservaItemRequest(item.getId(), 10))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated());
	}

	@Test
	void deveRetornar409QuandoPeriodoComecarNoUltimoDiaDeOutraReserva() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 1);
		long totalAntes = reservaRepository.count();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 5),
				LocalDate.of(2026, 12, 7),
				List.of(new ReservaItemRequest(item.getId(), 10))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		assertThat(reservaRepository.count()).isEqualTo(totalAntes);
	}

	@Test
	void naoDevePersistirNadaQuandoUmDosItensNaoTiverDisponibilidade() throws Exception {
		Cliente cliente = criarCliente();
		Item esgotado = criarItem("Item Esgotado", 10);
		Item disponivel = criarItem("Item Disponível", 10);
		salvarReserva(cliente, esgotado, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 10);
		long totalAntes = reservaRepository.count();

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 3),
				LocalDate.of(2026, 12, 7),
				List.of(
						new ReservaItemRequest(disponivel.getId(), 1),
						new ReservaItemRequest(esgotado.getId(), 1)
				)
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message", containsString("Item Esgotado")));

		assertThat(reservaRepository.count()).isEqualTo(totalAntes);
	}

	@Test
	void naoDeveConsiderarReservasCanceladas() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 5);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 5,
				StatusReserva.CANCELADA);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 3),
				LocalDate.of(2026, 12, 7),
				List.of(new ReservaItemRequest(item.getId(), 5))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated());
	}

	@Test
	void naoDeveConsiderarReservasForaDoPeriodo() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 5);
		salvarReserva(cliente, item, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 15), 5);

		ReservaRequest request = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 1),
				LocalDate.of(2026, 12, 5),
				List.of(new ReservaItemRequest(item.getId(), 5))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated());
	}

	@Test
	void deveRetornar404ParaReservaInexistente() throws Exception {
		mockMvc.perform(get("/reservas/{id}", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message", containsString("999999")));
	}

	@Test
	void deveCancelarReservaPendenteEConfirmadaComSucesso() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		Reserva pendente = salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), 2,
				StatusReserva.PENDENTE);
		Reserva confirmada = salvarReserva(cliente, item, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 7), 3,
				StatusReserva.CONFIRMADA);

		mockMvc.perform(patch("/reservas/{id}/cancelar", pendente.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(pendente.getId()))
				.andExpect(jsonPath("$.status").value("CANCELADA"));

		mockMvc.perform(patch("/reservas/{id}/cancelar", confirmada.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(confirmada.getId()))
				.andExpect(jsonPath("$.status").value("CANCELADA"));

		assertThat(reservaRepository.findById(pendente.getId()).orElseThrow().getStatus())
				.isEqualTo(StatusReserva.CANCELADA);
		assertThat(reservaRepository.findById(confirmada.getId()).orElseThrow().getStatus())
				.isEqualTo(StatusReserva.CANCELADA);
	}

	@Test
	void deveLiberarDisponibilidadeAposCancelarReserva() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 5);
		Reserva reserva = salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 5);

		ReservaRequest novaReserva = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 2),
				LocalDate.of(2026, 12, 4),
				List.of(new ReservaItemRequest(item.getId(), 5))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(novaReserva)))
				.andExpect(status().isConflict());

		mockMvc.perform(patch("/reservas/{id}/cancelar", reserva.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELADA"));

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(novaReserva)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDENTE"));
	}

	@Test
	void deveRetornar409AoCancelarReservaJaCanceladaRetiradaOuDevolvida() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		Reserva cancelada = salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), 1,
				StatusReserva.CANCELADA);
		Reserva retirada = salvarReserva(cliente, item, LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 4), 1,
				StatusReserva.RETIRADA);
		Reserva devolvida = salvarReserva(cliente, item, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6), 1,
				StatusReserva.DEVOLVIDA);

		mockMvc.perform(patch("/reservas/{id}/cancelar", cancelada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(patch("/reservas/{id}/cancelar", retirada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(patch("/reservas/{id}/cancelar", devolvida.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void deveRetornar404AoCancelarReservaInexistente() throws Exception {
		mockMvc.perform(patch("/reservas/{id}/cancelar", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message", containsString("999999")));
	}

	@Test
	void deveRemoverReservaPendenteECanceladaELiberarDisponibilidade() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 5);
		Reserva pendente = salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 5,
				StatusReserva.PENDENTE);
		Reserva cancelada = salvarReserva(cliente, item, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12), 2,
				StatusReserva.CANCELADA);

		mockMvc.perform(delete("/reservas/{id}", pendente.getId()))
				.andExpect(status().isNoContent());
		assertThat(reservaRepository.findById(pendente.getId())).isEmpty();

		mockMvc.perform(delete("/reservas/{id}", cancelada.getId()))
				.andExpect(status().isNoContent());
		assertThat(reservaRepository.findById(cancelada.getId())).isEmpty();

		ReservaRequest novaReserva = new ReservaRequest(
				cliente.getId(),
				LocalDate.of(2026, 12, 1),
				LocalDate.of(2026, 12, 5),
				List.of(new ReservaItemRequest(item.getId(), 5))
		);

		mockMvc.perform(post("/reservas")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(novaReserva)))
				.andExpect(status().isCreated());
	}

	@Test
	void deveRetornar409AoRemoverReservaRetiradaOuDevolvida() throws Exception {
		Cliente cliente = criarCliente();
		Item item = criarItem("Betoneira", 10);
		Reserva retirada = salvarReserva(cliente, item, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), 1,
				StatusReserva.RETIRADA);
		Reserva devolvida = salvarReserva(cliente, item, LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 4), 1,
				StatusReserva.DEVOLVIDA);

		mockMvc.perform(delete("/reservas/{id}", retirada.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		mockMvc.perform(delete("/reservas/{id}", devolvida.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));

		assertThat(reservaRepository.findById(retirada.getId())).isPresent();
		assertThat(reservaRepository.findById(devolvida.getId())).isPresent();
	}

	@Test
	void deveRetornar404AoRemoverReservaInexistente() throws Exception {
		mockMvc.perform(delete("/reservas/{id}", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message", containsString("999999")));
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

	private Reserva salvarReserva(Cliente cliente, Item item, LocalDate inicio, LocalDate fim, int quantidade) {
		return salvarReserva(cliente, item, inicio, fim, quantidade, StatusReserva.PENDENTE);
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
