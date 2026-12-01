# AlugaFácil API

API REST para gerenciamento de locação de mesas, cadeiras, ferramentas e
outros equipamentos.

## Objetivo

Organizar clientes, itens, reservas, retiradas e devoluções, evitando conflitos
de datas e reservas acima da disponibilidade.

## Tecnologias

- Java 21
- Spring Boot 4.1.2
- Spring Web MVC
- Spring Data JPA
- Bean Validation
- Flyway
- SQL Server
- H2 Database (`2.5.252`, modo Plug-and-Play e testes)
- Lombok
- JUnit 5 / MockMvc
- Maven

## Funcionalidades

- Cadastro de clientes (CRUD completo, filtro por nome e unicidade de documento/e-mail)
- Cadastro e gerenciamento de itens (CRUD e desativação lógica)
- Criação, consulta, cancelamento lógico e remoção segura de reservas com múltiplos itens
- Validação transacional de disponibilidade por período (`409 Conflict`)
- Registro e consulta de retiradas e devoluções vinculados à reserva
- Tratamento global de erros padronizado (`400`, `404`, `409`)
- Testes automatizados (95 testes cobrindo validação, repositórios, controllers e ciclo completo de reservas)

## Modelo de Dados (DER)

```mermaid
erDiagram
    CLIENTES ||--o{ RESERVAS : "realiza"
    RESERVAS ||--|{ RESERVA_ITENS : "contem"
    ITENS ||--o{ RESERVA_ITENS : "alocado_em"
    RESERVAS ||--o| RETIRADAS : "registra"
    RESERVAS ||--o| DEVOLUCOES : "finaliza"

    CLIENTES {
        bigint id PK
        varchar nome "NOT NULL"
        varchar documento "NOT NULL, UNIQUE"
        varchar telefone "NOT NULL"
        varchar email "NOT NULL, UNIQUE"
    }

    ITENS {
        bigint id PK
        varchar nome "NOT NULL"
        varchar descricao
        varchar categoria "NOT NULL"
        int quantidade_total "NOT NULL (> 0)"
        bit ativo "NOT NULL (DEFAULT 1)"
    }

    RESERVAS {
        bigint id PK
        bigint cliente_id FK "NOT NULL"
        date data_inicio "NOT NULL"
        date data_fim "NOT NULL"
        varchar status "PENDENTE | CONFIRMADA | RETIRADA | DEVOLVIDA | CANCELADA"
        datetime2 criado_em "NOT NULL"
    }

    RESERVA_ITENS {
        bigint id PK
        bigint reserva_id FK "NOT NULL"
        bigint item_id FK "NOT NULL"
        int quantidade "NOT NULL (> 0)"
    }

    RETIRADAS {
        bigint id PK
        bigint reserva_id FK "NOT NULL, UNIQUE"
        datetime2 data_retirada "NOT NULL"
        varchar observacao
    }

    DEVOLUCOES {
        bigint id PK
        bigint reserva_id FK "NOT NULL, UNIQUE"
        datetime2 data_devolucao "NOT NULL"
        varchar observacao
    }
```

## Endpoints da API

| Recurso | Método | Rota | Descrição | Retorno esperado |
| --- | --- | --- | --- | --- |
| Clientes | `POST` | `/clientes` | Cadastra um novo cliente | `201 Created` |
| Clientes | `GET` | `/clientes` | Lista clientes (filtro opcional `?nome=`) | `200 OK` |
| Clientes | `GET` | `/clientes/{id}` | Busca cliente por ID | `200 OK` |
| Clientes | `PUT` | `/clientes/{id}` | Atualiza os dados de um cliente | `200 OK` |
| Clientes | `DELETE` | `/clientes/{id}` | Remove um cliente | `204 No Content` |
| Itens | `POST` | `/itens` | Cadastra um novo item | `201 Created` |
| Itens | `GET` | `/itens` | Lista todos os itens | `200 OK` |
| Itens | `GET` | `/itens/{id}` | Busca item por ID | `200 OK` |
| Itens | `PUT` | `/itens/{id}` | Atualiza os dados de um item | `200 OK` |
| Itens | `PATCH` | `/itens/{id}/desativar` | Desativa logicamente um item | `204 No Content` |
| Reservas | `POST` | `/reservas` | Cria uma reserva com um ou mais itens | `201 Created` |
| Reservas | `GET` | `/reservas` | Lista todas as reservas | `200 OK` |
| Reservas | `GET` | `/reservas/{id}` | Busca reserva por ID | `200 OK` |
| Reservas | `PATCH` | `/reservas/{id}/cancelar` | Cancela logicamente uma reserva e libera a disponibilidade | `200 OK` |
| Reservas | `DELETE` | `/reservas/{id}` | Remove uma reserva sem retirada ou devolução registrada | `204 No Content` |
| Retiradas | `POST` | `/reservas/{reservaId}/retirada` | Registra a retirada da reserva (status `RETIRADA`) | `201 Created` |
| Retiradas | `GET` | `/reservas/{reservaId}/retirada` | Consulta a retirada de uma reserva | `200 OK` |
| Retiradas | `GET` | `/retiradas` | Lista todas as retiradas registradas | `200 OK` |
| Devoluções | `POST` | `/reservas/{reservaId}/devolucao` | Registra a devolução da reserva (status `DEVOLVIDA`) | `201 Created` |
| Devoluções | `GET` | `/reservas/{reservaId}/devolucao` | Consulta a devolução de uma reserva | `200 OK` |
| Devoluções | `GET` | `/devolucoes` | Lista todas as devoluções registradas | `200 OK` |

> Com a aplicação rodando em `http://localhost:8080`, consulte [Requisicoes.md](Requisicoes.md) para copiar payloads JSON e testar todos os endpoints.

### Tratamento padronizado de erros

As exceções da API são tratadas de forma centralizada (`GlobalExceptionHandler`) e retornam um JSON padronizado (`timestamp`, `status`, `error`, `message`, `path` e `fieldErrors`):

- **`400 Bad Request`**: falha de validação nos dados enviados (campos obrigatórios, formatos inválidos ou período inválido).
- **`404 Not Found`**: cliente, item, reserva, retirada ou devolução não encontrado.
- **`409 Conflict`**: conflito de unicidade (documento/e-mail já cadastrado), tentativa de reservar item inativo, falta de disponibilidade no período solicitado, transição inválida de status na reserva/retirada/devolução ou tentativa de remover reserva que já possui retirada/devolução.

## Regra principal (disponibilidade)

Uma reserva conflita com outra existente quando os períodos se sobrepõem segundo a fórmula:

```text
inicioExistente <= fimSolicitado
e
fimExistente >= inicioSolicitado
```

- **Datas adjacentes:** permitidas (ex.: reserva existente de `01` a `05` e nova reserva começando no dia `06` não conflitam).
- **Borda inclusiva:** se a nova reserva começar exatamente no último dia de uma reserva existente (ex.: `05`), há sobreposição e as quantidades são somadas.
- **Reservas canceladas ou devolvidas:** registros com status `CANCELADA` ou `DEVOLVIDA` são ignorados no cálculo de disponibilidade.
- **Consistência transacional:** a validação e a gravação ocorrem dentro de uma mesma transação com lock pessimista nos itens ordenados por `id` (`@Lock(LockModeType.PESSIMISTIC_WRITE)`), evitando condições de corrida e deadlocks. Se qualquer item exceder `quantidadeTotal`, a API retorna `409 Conflict` e nenhuma reserva parcial é persistida.

## Pré-requisitos

- JDK 21
- Git
- SQL Server *(opcional — necessário apenas quando desejar executar fora do modo H2 Plug-and-Play)*

Verifique a instalação:

```powershell
java -version
.\mvnw.cmd -version
```

## Configuração e execução da aplicação

A aplicação pode ser executada em **modo H2 Plug-and-Play** (sem instalação de banco externo) ou conectada ao **SQL Server**.

### Modo 1 — Plug-and-Play com H2 (padrão)

Caso nenhuma variável `SPRING_DATASOURCE_*` seja definida (e não exista um arquivo `application-local.properties`), a aplicação inicia automaticamente com banco **H2 em memória** configurado em modo `MSSQLServer`, executa as migrations do Flyway na subida e disponibiliza o console web do banco.

```powershell
# Windows PowerShell
.\mvnw.cmd spring-boot:run
```

```bash
# Linux/macOS
./mvnw spring-boot:run
```

Console H2 (com a aplicação em execução):
- **URL:** `http://localhost:8080/h2-console`
- **JDBC URL:** `jdbc:h2:mem:alugafacil`
- **User Name:** `sa`
- **Password:** *(em branco)*

### Modo 2 — SQL Server

> **Primeira execução:** antes de subir a aplicação pela primeira vez no SQL Server, crie o banco vazio (`CREATE DATABASE alugafacil;`). O **Flyway** executará as migrations automaticamente para criar tabelas, relacionamentos e índices.

As credenciais não devem ser gravadas no Git. Passe a conexão via variáveis de ambiente `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` e `SPRING_DATASOURCE_PASSWORD`, ou pelo arquivo local opcional `src/main/resources/application-local.properties` (ignorado pelo Git; modelo em [application-example.properties](src/main/resources/application-example.properties)).

```powershell
# Windows PowerShell
$env:SPRING_DATASOURCE_URL = "jdbc:sqlserver://localhost:1433;databaseName=alugafacil;encrypt=true;trustServerCertificate=true"
$env:SPRING_DATASOURCE_USERNAME = "sa"
$env:SPRING_DATASOURCE_PASSWORD = "sua-senha-local"
```

```bash
# Linux/macOS
export SPRING_DATASOURCE_URL='jdbc:sqlserver://localhost:1433;databaseName=alugafacil;encrypt=true;trustServerCertificate=true'
export SPRING_DATASOURCE_USERNAME='sa'
export SPRING_DATASOURCE_PASSWORD='sua-senha-local'
```

Depois, inicie a aplicação com o mesmo comando do Modo 1.

## Executar os testes

Por padrão, a suíte executa em H2 em memória:

```powershell
# Windows PowerShell
.\mvnw.cmd test
```

```bash
# Linux/macOS
./mvnw test
```

Para executar a suíte contra o SQL Server local, defina as variáveis `TEST_DATASOURCE_*` na sessão antes de rodar o Maven:

```powershell
$env:TEST_DATASOURCE_URL = "jdbc:sqlserver://localhost:1433;databaseName=alugafacil;encrypt=true;trustServerCertificate=true"
$env:TEST_DATASOURCE_USERNAME = "sa"
$env:TEST_DATASOURCE_PASSWORD = "sua-senha-local"
.\mvnw.cmd test
```

## Organização do trabalho

O desenvolvimento é acompanhado por um quadro Kanban:

```text
Backlog -> In progress -> Done
```

As issues são classificadas como `Task`, `Feature` ou `Bug`.
