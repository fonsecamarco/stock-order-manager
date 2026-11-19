# Stock Order Manager 📦

Sistema backend para **gerenciamento de estoque, catálogo de produtos e processamento de pedidos**, desenvolvido com uma arquitetura em camadas, seguindo boas práticas corporativas de desenvolvimento em **Spring Boot**.

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-6DB33F?style=flat&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-336791?style=flat&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat&logo=docker&logoColor=white)](https://www.docker.com/)

---

## 📚 Sumário

- [Visão Geral](#-visão-geral)
- [Tecnologias e Conceitos](#-tecnologias-e-conceitos)
- [Arquitetura em Camadas](#-arquitetura-em-camadas)
- [Estrutura de Pacotes](#-estrutura-de-pacotes)
- [Como Executar](#-como-executar)
- [Documentação das Rotas REST](#-documentação-das-rotas-rest)
- [Funcionalidades e Regras de Negócio](#-funcionalidades-e-regras-de-negócio)
- [Tratamento de Erros](#-tratamento-de-erros)
- [Melhorias Futuras](#-melhorias-futuras)

---

## 🔍 Visão Geral

A aplicação expõe uma API REST para administrar produtos (catálogo e controle de estoque) e pedidos (criação, consulta e cancelamento), com regras de negócio aplicadas em uma camada de serviço transacional e validação centralizada de entrada e de exceções.

---

## 🛠️ Tecnologias e Conceitos

| Categoria | Tecnologias / Recursos |
| --- | --- |
| **Linguagem** | Java 21 (Records para DTOs, Streams API) |
| **Framework** | Spring Boot (Spring Web, Spring Data JPA, Bean Validation) |
| **Persistência** | PostgreSQL 15 via Hibernate/JPA |
| **Validação** | `@Valid`, `@NotNull`, `@NotBlank`, `@Positive` |
| **Containerização** | Docker & Docker Compose |
| **Testes** | JUnit 5 e Mockito (isolamento completo) |
| **Integridade de Dados** | `@Transactional`, histórico de preço unitário, sincronização automática de estoque |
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
        DTO[Dtos<br/>Request / Response]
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
└── exceptions/     # Exceções customizadas e handler global
```

---

## 🚀 Como Executar

O banco de dados **PostgreSQL 15** é provisionado via **Docker Compose**.

### Pré-requisitos

- [Docker / Docker Desktop](https://www.docker.com/) instalado e em execução
- JDK 21

### Passos

1. Suba o container do banco de dados na raiz do projeto:

   ```bash
   docker compose up -d
   ```

2. Inicie a aplicação:

   ```bash
   ./mvnw spring-boot:run
   ```

   A aplicação se conectará automaticamente na porta `5432` e criará a estrutura de tabelas via Hibernate JPA.

3. Para encerrar mantendo a persistência dos dados:

   ```bash
   docker compose down
   ```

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
| `PUT` | `/produtos/{id}/baixa-estoque` | `id` (path), `quantidade` (query) | `200 OK` | Dá baixa manual no estoque |
| `PUT` | `/produtos/{id}/repor-estoque` | `id` (path), `quantidade` (query) | `200 OK` | Repõe o estoque de um produto |

### Módulo de Pedidos — `/pedidos`

| Método | Endpoint | Parâmetros | Sucesso | Descrição |
| --- | --- | --- | :---: | --- |
| `POST` | `/pedidos` | corpo JSON | `201 Created` | Cria um pedido com abate automático de estoque |
| `GET` | `/pedidos` | — | `200 OK` | Lista todos os pedidos |
| `GET` | `/pedidos/{id}` | `id` (path) | `200 OK` | Busca um pedido pelo ID |
| `PUT` | `/pedidos/{id}/cancelar` | `id` (path) | `200 OK` | Cancela um pedido e estorna os itens ao estoque |

---

## 🎯 Funcionalidades e Regras de Negócio

### 🛍️ Módulo de Produtos

- [x] **Listagem de Produtos** — retorna todo o catálogo cadastrado.
- [x] **Busca por ID** — retorna dados detalhados ou `404 Not Found`.
- [x] **Cadastro de Produto** — valida campos obrigatórios e impede nomes duplicados (`400 Bad Request`).
- [x] **Edição de Produto** — garante que o novo nome não pertença a outro produto.
- [x] **Remoção de Produto** — exclui o produto do banco.
- [x] **Baixa Manual de Estoque** — subtrai quantidade do saldo com validação de limite.
- [x] **Reposição de Estoque** — adiciona quantidade com validação de valor maior que zero (`400 Bad Request`).

### 🛒 Módulo de Pedidos

- [x] **Criação de Pedido** — valida o saldo em estoque de cada item, deduz do estoque, grava o preço unitário do momento e calcula o valor total.
- [x] **Listagem e Consulta por ID** — retorna o histórico de pedidos e seus itens associados.
- [x] **Cancelamento de Pedido** — atualiza o status para `CANCELADO`, devolve os itens ao estoque e impede cancelamentos duplicados.

---

## ⚠️ Tratamento de Erros

As exceções são capturadas de forma centralizada pelo `GlobalExceptionHandler` (`@RestControllerAdvice`), que padroniza todas as respostas de erro no formato `StandardError`.

| Código | Situação |
| :---: | --- |
| `400 Bad Request` | Violações de Bean Validation e regras de negócio |
| `404 Not Found` | Recurso não encontrado |
| `500 Internal Server Error` | Erros inesperados |

---

## 🔮 Melhorias Futuras

### ⚡ Resiliência (Redis)

- Cache de consultas frequentes de produtos e pedidos.
- Controle de concorrência e locks distribuídos para baixas de estoque.
- Rate limiting por cliente via Redis.

### 📨 Mensageria

- Publicação de eventos de domínio (ex.: `PedidoCriado`, `PedidoCancelado`) em um broker.
- Processamento assíncrono de notificações e integração com outros sistemas.
- Dead Letter Queue (DLQ) para reprocessamento e auditoria de falhas.

---

Desenvolvido com Java 21 e Spring Boot.
