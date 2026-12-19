# Stock Order Manager 📦

**[Demo pública no Swagger](https://stock-api-production-663783e1.up.railway.app/swagger-ui.html)** · Somente consultas a produtos e pedidos fictícios.

Sistema backend para **gerenciamento de estoque, catálogo de produtos e processamento de pedidos**, desenvolvido com uma arquitetura em camadas, seguindo boas práticas corporativas de desenvolvimento em **Spring Boot**.

[![CI](https://github.com/fonsecamarco/stock-order-manager/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/fonsecamarco/stock-order-manager/actions/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?style=flat&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-336791?style=flat&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat&logo=docker&logoColor=white)](https://www.docker.com/)

---

## 📚 Sumário

- [Visão Geral](#-visão-geral)
- [Tecnologias e Conceitos](#-tecnologias-e-conceitos)
- [Arquitetura em Camadas](#-arquitetura-em-camadas)
- [Estrutura de Pacotes](#-estrutura-de-pacotes)
- [Como Executar](#-como-executar)
- [Testes](#-testes)
- [Documentação Interativa (Swagger)](#-documentação-interativa-swagger)
- [Documentação das Rotas REST](#-documentação-das-rotas-rest)
- [Funcionalidades e Regras de Negócio](#-funcionalidades-e-regras-de-negócio)
- [Concorrência e Integridade de Estoque](#-concorrência-e-integridade-de-estoque)
- [Tratamento de Erros](#-tratamento-de-erros)

---

## 🔍 Visão Geral

A aplicação expõe uma API REST para administrar produtos (catálogo e controle de estoque) e pedidos (criação, consulta e cancelamento), com regras de negócio aplicadas em uma camada de serviço transacional e validação centralizada de entrada e de exceções.

A autenticação JWT está fora do escopo deste projeto de portfólio.

---

## 🛠️ Tecnologias e Conceitos

| Categoria | Tecnologias / Recursos |
| --- | --- |
| **Linguagem** | Java 21 (Records para DTOs, Streams API) |
| **Framework** | Spring Boot (Spring Web, Spring Data JPA, Bean Validation) |
| **Persistência** | PostgreSQL 15 via Hibernate/JPA |
| **Documentação** | springdoc-openapi (Swagger UI / OpenAPI 3) |
| **Concorrência** | Lock pessimista do JPA (`@Lock(PESSIMISTIC_WRITE)` / `SELECT ... FOR UPDATE`) |
| **Validação** | `@Valid`, `@NotNull`, `@NotBlank`, `@Positive`, `@Min` |
| **Containerização** | Docker & Docker Compose |
| **Testes** | JUnit 5, Mockito, H2 em memória, PostgreSQL 15 via Testcontainers e cobertura com JaCoCo |
| **Integridade de Dados** | `@Transactional`, enum de status, `unique` no nome do produto, histórico de preço unitário |
| **Tratamento de Exceções** | `@RestControllerAdvice` com respostas padronizadas (`StandardError`) |

---

## 🏗️ Arquitetura em Camadas

A aplicação segue uma arquitetura em camadas com responsabilidades bem definidas e fluxo de dependência unidirecional: a **camada de apresentação** (Controller) nunca acessa diretamente a persistência, delegando toda a regra de negócio à **camada de serviço**.

```mermaid
flowchart TD
    subgraph Client["Cliente"]
        C[Cliente HTTP / REST]
    end

    subgraph Presentation["Camada de Apresentação"]
        CTRL[Controller<br/>ProdutoController / PedidoController]
    end

    subgraph Application["Camada de Aplicação"]
        DTO[DTOs<br/>Request / Response]
        SVC[Service<br/>ProdutoService / PedidoService]
        VAL[Bean Validation]
    end

    subgraph Domain["Camada de Domínio"]
        ENT[Entities / Models<br/>Produto, Pedido, ItemPedido]
        EXC[Exceptions<br/>RegraDeNegocioException<br/>ResourceNotFoundException]
    end

    subgraph Persistence["Camada de Persistência"]
        REPO[Repositories<br/>ProdutoRepository / PedidoRepository]
        DB[(PostgreSQL)]
    end

    subgraph CrossCutting["Cross-Cutting"]
        ADV[GlobalExceptionHandler<br/>@RestControllerAdvice]
    end

    C --> CTRL
    CTRL --> DTO
    DTO --> SVC
    SVC --> REPO
    REPO --> ENT
    REPO --> DB
    VAL --> CTRL
    EXC --> SVC
    ADV --> CTRL
```

### Estrutura de Pacotes

```
com.marco.stockordermanager
├── controller/     # Endpoints REST (@RestController)
├── dto/            # Objetos de transferência (Request/Response)
├── service/        # Regras de negócio e orquestração (@Service)
├── repository/     # Acesso a dados (@Repository / Spring Data JPA)
├── model/          # Entidades JPA (@Entity)
├── config/         # Configurações (OpenAPI/Swagger)
└── exceptions/     # Exceções customizadas e handler global
```

---

## 🚀 Como Executar

Com Docker e Docker Compose em execução, rode o comando abaixo na raiz do repositório. [Instalação do Docker Compose](https://docs.docker.com/compose/install/)

```bash
docker compose up --build
```

O Dockerfile empacota a API com Java 21. O Compose inicia a API quando o PostgreSQL 15 aceita conexões. Abra o [Swagger UI](http://localhost:8080/swagger-ui.html) após a inicialização.

Para encerrar, pressione Ctrl+C e rode `docker compose down`. Os dados ficam no volume `postgres_data`.

### Executar a API pelo Maven

Para executar a API no host com o JDK 21, suba apenas o banco pelo Compose.

```bash
docker compose up -d postgres
./mvnw spring-boot:run
```

No PowerShell, use `.\mvnw.cmd spring-boot:run`. A conexão local padrão usa `localhost:5432/stock_db`. Use `DB_URL` para apontar a API no host para outro banco. `DB_USERNAME` e `DB_PASSWORD` configuram as credenciais da API e do Compose. O PostgreSQL aplica as credenciais de inicialização ao criar um volume novo.

---

## 🧪 Testes

A suíte completa precisa do Docker em execução. O Testcontainers provisiona o PostgreSQL 15 para os testes de concorrência.

O [workflow de CI](.github/workflows/ci.yml) executa a mesma verificação com Java 21 em pushes para `main` e em pull requests. O Docker do runner Ubuntu é usado pelo Testcontainers.

```bash
./mvnw -B verify
```

No PowerShell, use `.\mvnw.cmd -B verify`.

O JaCoCo gera o relatório da suíte completa durante a fase `verify`. Para consultar a cobertura localmente, abra `target/site/jacoco/index.html`. No GitHub, abra uma execução concluída com sucesso do workflow **CI**, baixe `jacoco-coverage` na seção **Artifacts**, extraia o ZIP e abra o `index.html`.

- **Testes unitários:** `ProdutoServiceTest` e `PedidoServiceTest` usam JUnit 5 + Mockito, sem dependência de banco.
- **Fluxo da API:** `PedidoFlowIntegrationTest` usa `MockMvc` e H2 para cobrir o fluxo pedido→estoque→cancelamento, as validações (`400`/`404`), nome duplicado e o endpoint OpenAPI.
- **Concorrência:** `CancelamentoConcorrenteIntegrationTest` usa `MockMvc` e PostgreSQL para testar duas requisições simultâneas sobre o mesmo pedido e sobre pedidos distintos que compartilham um produto.
- **Teste de contexto:** `StockOrderManagerApplicationTests` sobe o contexto com o profile `test` e **H2 em memória** (`src/test/resources/application-test.properties`), dispensando Docker e PostgreSQL.

---

## 📘 Documentação Interativa (Swagger)

Com a aplicação em execução, a documentação da API fica disponível em:

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

O springdoc gera a documentação automaticamente a partir dos controllers e DTOs.

Para publicar a demonstração, use um banco PostgreSQL dedicado e vazio e configure `SPRING_PROFILES_ACTIVE=demo`. O perfil cria três produtos e dois pedidos fictícios na inicialização. O Swagger permite executar consultas, e a API recusa operações de escrita nesse perfil.

---

## 🔌 Documentação das Rotas REST

### Módulo de Produtos — `/produtos`

| Método | Endpoint | Parâmetros | Sucesso | Descrição |
| --- | --- | --- | :---: | --- |
| `GET` | `/produtos` | — | `200 OK` | Lista todo o catálogo de produtos |
| `GET` | `/produtos/{id}` | `id` (path) | `200 OK` | Busca um produto pelo ID |
| `POST` | `/produtos` | corpo JSON | `201 Created` | Cadastra um novo produto |
| `PUT` | `/produtos/{id}` | `id` (path), corpo JSON | `200 OK` | Atualiza um produto existente |
| `DELETE` | `/produtos/{id}` | `id` (path) | `204 No Content` | Remove um produto |
| `PUT` | `/produtos/{id}/baixa-estoque` | `id` (path), `quantidade` (query, inteiro positivo obrigatório) | `200 OK` | Dá baixa manual no estoque |
| `PUT` | `/produtos/{id}/repor-estoque` | `id` (path), `quantidade` (query) | `200 OK` | Repõe o estoque de um produto |

### Módulo de Pedidos — `/pedidos`

| Método | Endpoint | Parâmetros | Sucesso | Descrição |
| --- | --- | --- | :---: | --- |
| `POST` | `/pedidos` | corpo JSON | `201 Created` | Cria um pedido com abate automático de estoque |
| `GET` | `/pedidos` | — | `200 OK` | Lista todos os pedidos |
| `GET` | `/pedidos/{id}` | `id` (path) | `200 OK` | Busca um pedido pelo ID |
| `PUT` | `/pedidos/{id}/cancelar` | `id` (path) | `200 OK` | Cancela um pedido e estorna os itens. Retorna `400` se já estiver cancelado ou se um estorno ultrapassar o limite de estoque. |

---

## 🎯 Funcionalidades e Regras de Negócio

### 🛍️ Módulo de Produtos

- [x] **Listagem de Produtos** — retorna todo o catálogo cadastrado.
- [x] **Busca por ID** — retorna dados detalhados ou `404 Not Found`.
- [x] **Cadastro de Produto** — exige preço positivo com até 36 dígitos inteiros e duas casas decimais. Valida os campos obrigatórios e impede nomes duplicados (`400 Bad Request` ou `409 Conflict` em corrida).
- [x] **Edição de Produto** — aplica a mesma validação de preço do cadastro e garante que o novo nome não pertença a outro produto.
- [x] **Remoção de Produto** — exclui o produto do banco.
- [x] **Baixa Manual de Estoque** — subtrai quantidade do saldo, exigindo valor maior que zero e validando o limite.
- [x] **Reposição de Estoque** — exige quantidade positiva e aceita saldo de até 2.147.483.647 unidades por produto. Se a soma ultrapassar o limite, retorna `400 Bad Request` e preserva o saldo.

### 🛒 Módulo de Pedidos

- [x] **Criação de Pedido** — valida o saldo em estoque de cada item, deduz do estoque sob **lock pessimista do banco** (evita venda concorrente do mesmo item), grava o preço unitário do momento e calcula o valor total.
- [x] **Listagem e Consulta por ID** — retorna o histórico de pedidos e seus itens associados.
- [x] **Cancelamento de Pedido** — atualiza o status para `CANCELADO`, devolve os itens ao estoque e impede cancelamentos duplicados. Se algum estorno ultrapassar o limite de estoque, a transação é revertida e o pedido permanece `CRIADO`.

---

## 🔒 Concorrência e Integridade de Estoque

Na criação do pedido, o serviço trava a linha de cada produto antes de consultar e baixar o saldo. No cancelamento, trava primeiro a linha do pedido e depois confere o status. Se o pedido já estiver cancelado, a API retorna `400` e o estoque permanece com um único estorno.

Para pedidos distintos que compartilham um produto, o saldo é carregado na consulta que trava o produto. O relacionamento entre item e produto tem carregamento sob demanda, permitindo ordenar os itens por ID antes de consultar o saldo.

| Item | Estratégia |
| --- | --- |
| Anotação | `@Lock(LockModeType.PESSIMISTIC_WRITE)` em `PedidoRepository.findByIdForUpdate` e `ProdutoRepository.findByIdForUpdate` |
| Ordem de aquisição | No cancelamento, o pedido vem primeiro. As travas dos produtos são adquiridas em ordem crescente de ID. |
| Escopo | Dentro do `@Transactional` do serviço. O commit ou rollback libera as travas. |
| Escritas de estoque | `darBaixaEstoque`, `reporEstoque` e `update` também usam a leitura travada |

Consultas comuns por ID continuam usando `findById`, sem solicitar trava de escrita.

---

## ⚠️ Tratamento de Erros

As exceções são capturadas de forma centralizada pelo `GlobalExceptionHandler` (`@RestControllerAdvice`), que padroniza todas as respostas de erro no formato `StandardError`.

| Código | Situação |
| :---: | --- |
| `400 Bad Request` | Violações de Bean Validation, incluindo item nulo no pedido, parâmetros obrigatórios ausentes ou com formato inválido, regras de negócio e corpo JSON ausente ou malformado |
| `404 Not Found` | Recurso ou rota inexistente |
| `409 Conflict` | Violação de integridade do banco (ex.: nome de produto duplicado) |
| `500 Internal Server Error` | Erros inesperados |

---

Desenvolvido com Java 21 e Spring Boot.
