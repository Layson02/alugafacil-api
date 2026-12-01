# Exemplos de Requisições — AlugaFácil API

Guia rápido com payloads JSON prontos para testar todos os endpoints da API
no **Insomnia**, **Postman**, **Thunder Client** ou `curl`.

- **URL base:** `http://localhost:8080`
- **Cabeçalho para requisições com corpo JSON:** `Content-Type: application/json`
- **Observação:** a sequência abaixo assume o banco limpo (modo **H2 Plug-and-Play** iniciado com `.\mvnw.cmd spring-boot:run`). Caso utilize um **SQL Server** já povoado, ajuste os IDs (`clienteId`, `itemId` e IDs na URL) conforme os registros retornados na criação.

---

## 1. Clientes (`/clientes`)

### Cadastrar cliente 1 (`POST /clientes`) — `201 Created`

```json
{
  "nome": "Maria Silva",
  "documento": "12345678901",
  "telefone": "83999990001",
  "email": "maria.silva@email.com"
}
```

### Cadastrar cliente 2 (`POST /clientes`) — `201 Created` *(para testar remoção)*

```json
{
  "nome": "João Souza",
  "documento": "98765432100",
  "telefone": "83999990002",
  "email": "joao.souza@email.com"
}
```

### Listar e buscar clientes (`GET`) — `200 OK`

- Listar todos: `GET http://localhost:8080/clientes`
- Filtrar por nome: `GET http://localhost:8080/clientes?nome=Maria`
- Buscar por ID: `GET http://localhost:8080/clientes/1`

### Atualizar cliente (`PUT /clientes/1`) — `200 OK`

```json
{
  "nome": "Maria Silva Santos",
  "documento": "12345678901",
  "telefone": "83988887777",
  "email": "maria.santos@email.com"
}
```

### Remover cliente (`DELETE /clientes/2`) — `204 No Content`

- `DELETE http://localhost:8080/clientes/2`

### Exemplos de erro esperados em Clientes

- **E-mail ou documento duplicado (`POST /clientes`) — `409 Conflict`:**

```json
{
  "nome": "Outro Cliente",
  "documento": "12345678901",
  "telefone": "83999990003",
  "email": "outro@email.com"
}
```

- **Dados inválidos (`POST /clientes`) — `400 Bad Request`:**

```json
{
  "nome": "",
  "documento": "11122233344",
  "telefone": "83999990004",
  "email": "email-invalido"
}
```

- **Cliente inexistente (`GET /clientes/999999`) — `404 Not Found`**

---

## 2. Itens (`/itens`)

### Cadastrar item 1 (`POST /itens`) — `201 Created`

```json
{
  "nome": "Betoneira 400L",
  "descricao": "Betoneira elétrica 400 litros",
  "categoria": "Construção",
  "quantidadeTotal": 10
}
```

### Cadastrar item 2 (`POST /itens`) — `201 Created`

```json
{
  "nome": "Andaime Metálico",
  "descricao": "Módulo 1,5m x 1,0m",
  "categoria": "Construção",
  "quantidadeTotal": 10
}
```

### Cadastrar item 3 (`POST /itens`) — `201 Created` *(para testar desativação)*

```json
{
  "nome": "Escada Extensível",
  "descricao": "Alumínio até 6 metros",
  "categoria": "Acesso",
  "quantidadeTotal": 5
}
```

### Listar e buscar itens (`GET`) — `200 OK`

- Listar todos: `GET http://localhost:8080/itens`
- Buscar por ID: `GET http://localhost:8080/itens/1`

### Atualizar item (`PUT /itens/1`) — `200 OK`

```json
{
  "nome": "Betoneira 400L",
  "descricao": "Betoneira elétrica monofásica 400 litros",
  "categoria": "Construção",
  "quantidadeTotal": 10
}
```

### Desativar item (`PATCH /itens/3/desativar`) — `204 No Content`

- `PATCH http://localhost:8080/itens/3/desativar`

---

## 3. Reservas e Regra de Disponibilidade (`/reservas`)

Considerando o cliente `1` e os itens `1` (`Betoneira 400L`, `quantidadeTotal = 10`),
`2` (`Andaime Metálico`, `quantidadeTotal = 10`) e `3` (`Escada Extensível`, desativada):

### 3.1. Reserva válida (`POST /reservas`) — `201 Created`

Aloca `4` unidades do item `1` de `01/12/2026` a `05/12/2026` (restam `6` no período):

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-01",
  "dataFim": "2026-12-05",
  "itens": [
    {
      "itemId": 1,
      "quantidade": 4
    }
  ]
}
```

### 3.2. Sobreposição dentro do limite (`POST /reservas`) — `201 Created`

Período `03/12/2026` a `07/12/2026` sobrepõe a reserva anterior (`4 + 6 = 10`, exatamente no limite):

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-03",
  "dataFim": "2026-12-07",
  "itens": [
    {
      "itemId": 1,
      "quantidade": 6
    }
  ]
}
```

### 3.3. Conflito por soma acima do total (`POST /reservas`) — `409 Conflict`

Solicita mais `1` unidade no período `03/12/2026` a `07/12/2026` (`10 + 1 > 10`):

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-03",
  "dataFim": "2026-12-07",
  "itens": [
    {
      "itemId": 1,
      "quantidade": 1
    }
  ]
}
```

### 3.4. Datas adjacentes permitidas (`POST /reservas`) — `201 Created`

Começa em `06/12/2026` (dia seguinte ao fim da reserva `01–05`, sobrepondo apenas a reserva `03–07` de `6` unidades -> `6 + 4 = 10`):

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-06",
  "dataFim": "2026-12-07",
  "itens": [
    {
      "itemId": 1,
      "quantidade": 4
    }
  ]
}
```

### 3.5. Borda inclusiva no último dia (`POST /reservas`) — `409 Conflict`

Começa em `05/12/2026` (mesmo dia em que termina a reserva `01–05`, gerando conflito):

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-05",
  "dataFim": "2026-12-07",
  "itens": [
    {
      "itemId": 1,
      "quantidade": 1
    }
  ]
}
```

### 3.6. Rollback multi-item (`POST /reservas`) — `409 Conflict`

O item `2` tem disponibilidade, mas o item `1` está esgotado no período; nada é persistido:

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-01",
  "dataFim": "2026-12-05",
  "itens": [
    {
      "itemId": 2,
      "quantidade": 1
    },
    {
      "itemId": 1,
      "quantidade": 1
    }
  ]
}
```

### 3.7. Item inativo (`POST /reservas`) — `409 Conflict`

Tenta reservar o item `3` desativado anteriormente:

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-01",
  "dataFim": "2026-12-05",
  "itens": [
    {
      "itemId": 3,
      "quantidade": 1
    }
  ]
}
```

### 3.8. Erros de validação e busca inexistente

- **Período inválido (`dataFim` anterior a `dataInicio`) — `400 Bad Request`:**

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-10",
  "dataFim": "2026-12-05",
  "itens": [
    {
      "itemId": 1,
      "quantidade": 1
    }
  ]
}
```

- **Item duplicado na mesma reserva — `400 Bad Request`:**

```json
{
  "clienteId": 1,
  "dataInicio": "2026-12-10",
  "dataFim": "2026-12-12",
  "itens": [
    {
      "itemId": 2,
      "quantidade": 1
    },
    {
      "itemId": 2,
      "quantidade": 2
    }
  ]
}
```

- **Reserva inexistente (`GET /reservas/999999`) — `404 Not Found`**

### 3.9. Consultar reservas gravadas (`GET`) — `200 OK`

- Listar todas (após a sequência acima, deve retornar apenas as **3** reservas válidas): `GET http://localhost:8080/reservas`
- Buscar por ID: `GET http://localhost:8080/reservas/1`

---

## 4. Ciclo de Vida: Cancelamento, Remoção, Retiradas e Devoluções

Dando sequência às **3** reservas válidas criadas na seção anterior (`1`, `2` e `3`):

### 4.1. Cancelar reserva (`PATCH /reservas/3/cancelar`) — `200 OK`

Cancela logicamente a reserva `3`, alterando seu status para `CANCELADA` e liberando a disponibilidade dos itens reservados:

- `PATCH http://localhost:8080/reservas/3/cancelar`

### 4.2. Remover reserva (`DELETE /reservas/3`) — `204 No Content`

Remove fisicamente a reserva `3` (permitido enquanto não houver retirada ou devolução registrada):

- `DELETE http://localhost:8080/reservas/3`

### 4.3. Registrar retirada (`POST /reservas/1/retirada`) — `201 Created`

Registra a retirada da reserva `1`, atualizando o status da reserva para `RETIRADA`. Tanto o corpo JSON quanto o campo `dataRetirada` são opcionais (quando omitida, a API utiliza a data e hora atuais):

```json
{
  "observacao": "Equipamento conferido e entregue sem avarias"
}
```

### 4.4. Consultar retiradas (`GET`) — `200 OK`

- Consultar retirada da reserva `1`: `GET http://localhost:8080/reservas/1/retirada`
- Listar todas as retiradas: `GET http://localhost:8080/retiradas`

### 4.5. Registrar devolução (`POST /reservas/1/devolucao`) — `201 Created`

Registra a devolução da reserva `1`, atualizando o status da reserva para `DEVOLVIDA` e liberando os itens no cálculo de disponibilidade. Assim como na retirada, o corpo JSON e o campo `dataDevolucao` são opcionais:

```json
{
  "observacao": "Equipamento devolvido em perfeito estado"
}
```

### 4.6. Consultar devoluções (`GET`) — `200 OK`

- Consultar devolução da reserva `1`: `GET http://localhost:8080/reservas/1/devolucao`
- Listar todas as devoluções: `GET http://localhost:8080/devolucoes`

### 4.7. Exemplos de erro esperados no ciclo de vida

- **Devolução sem retirada prévia (`POST /reservas/2/devolucao`) — `409 Conflict`:** a reserva `2` ainda está `PENDENTE`.
- **Retirada duplicada ou de reserva já devolvida (`POST /reservas/1/retirada`) — `409 Conflict`:** a reserva `1` já foi devolvida.
- **Cancelar ou remover reserva já retirada/devolvida (`PATCH /reservas/1/cancelar` ou `DELETE /reservas/1`) — `409 Conflict`:** a reserva `1` possui retirada/devolução registrada.
- **Retirada não encontrada (`GET /reservas/2/retirada` ou `GET /reservas/999999/retirada`) — `404 Not Found`**

---

[Voltar para o README](./README.md)
