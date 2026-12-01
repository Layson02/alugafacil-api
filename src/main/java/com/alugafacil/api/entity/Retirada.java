package com.alugafacil.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(
		name = "retiradas",
		uniqueConstraints = @UniqueConstraint(name = "uk_retiradas_reserva", columnNames = "reserva_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class Retirada {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull(message = "A reserva da retirada é obrigatória")
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "reserva_id", nullable = false, unique = true)
	@ToString.Exclude
	private Reserva reserva;

	@Column(name = "data_retirada", nullable = false)
	private LocalDateTime dataRetirada;

	@Size(max = 500, message = "A observação deve ter no máximo 500 caracteres")
	@Column(name = "observacao", length = 500)
	private String observacao;

	@PrePersist
	public void preencherDataRetiradaPadrao() {
		if (this.dataRetirada == null) {
			this.dataRetirada = LocalDateTime.now();
		}
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Retirada other)) {
			return false;
		}
		return id != null && Objects.equals(id, other.id);
	}

	@Override
	public int hashCode() {
		return getClass().hashCode();
	}
}
