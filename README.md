# Stock Order Manager 📦

Sistema backend para **gerenciamento de estoque, catálogo de produtos e processamento de pedidos**, desenvolvido com uma arquitetura em camadas, seguindo boas práticas corporativas de desenvolvimento em **Spring Boot**.

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-6DB33F?style=flat&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-336791?style=flat&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Redis](https://img.shields.io/badge/Redis-7-DC382D?style=flat&logo=redis&logoColor=white)](https://redis.io/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat&logo=docker&logoColor=white)](https://www.docker.com/)

---

## 📚 Sumário

- [Visão Geral](#-visão-geral)
- [Tecnologias e Conceitos](#-tecnologias-e-conceitos)
- [Arquitetura em Camadas](#-arquitetura-em-camadas)
- [Estrutura de Pacotes](#-estrutura-de-pacotes)
- [Como Executar](#-como-executar)
- [Testes](#-testes)
- [Documentação das Rotas REST](#-documentação-das-rotas-rest)
- [Funcionalidades e Regras de Negócio](#-funcionalidades-e-regras-de-negócio)
- [Cache com Redis](#-cache-com-redis)
- [Locks Distribuídos](#-locks-distribuídos)
- [Rate Limiting](#-rate-limiting)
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
| **Cache** | Redis 7 + Spring Cache (`@Cacheable` / `@CacheEvict`) |
| **Concorrência** | Locks distribuídos no Redis (`SET NX PX` + liberação via Lua) |
| **Proteção** | Rate limiting por cliente no Redis (janela fixa) |
| **Validação** | `@Valid`, `@NotNull`, `@NotBlank`, `@Positive` |
| **Containerização** | Docker & Docker Compose |
| **Testes** | JUnit 5 e Mockito (isolamento completo); contexto com H2 em memória (profile `test`) |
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

1. Suba os containers (PostgreSQL + Redis) na raiz do projeto:

   ```bash
   docker compose up -d
   ```

2. Inicie a aplicação:

   ```bash
   ./mvnw spring-boot:run
   ```

   A aplicação se conectará automaticamente no PostgreSQL (`5432`) e no Redis (`6379`), criando a estrutura de tabelas via Hibernate JPA.

3. Para encerrar mantendo a persistência dos dados:

   ```bash
   docker compose down
   ```

---

## 🧪 Testes

```bash
./mvnw test
```

- **Testes unitários:** `ProdutoServiceTest` e `PedidoServiceTest` usam JUnit 5 + Mockito, sem dependência de banco.
- **Teste de contexto:** `StockOrderManagerApplicationTests` sobe o contexto com o profile `test` e **H2 em memória** (`src/test/resources/application-test.properties`), dispensando Docker/PostgreSQL/Redis.
- O profile `test` sobrescreve apenas o datasource; a configuração de produção continua no `application.properties`.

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

- [x] **Criação de Pedido** — valida o saldo em estoque de cada item, deduz do estoque sob **lock distribuído** (evita venda concorrente do mesmo item), grava o preço unitário do momento e calcula o valor total.
- [x] **Listagem e Consulta por ID** — retorna o histórico de pedidos e seus itens associados.
- [x] **Cancelamento de Pedido** — atualiza o status para `CANCELADO`, devolve os itens ao estoque e impede cancelamentos duplicados.

---

## ⚡ Cache com Redis

As leituras do catálogo de produtos são cacheadas no Redis via Spring Cache, reduzindo consultas ao banco em endpoints de alta frequência.

| Item | Estratégia |
| --- | --- |
| Cache | `produtos` |
| Chaves | `todos` (listagem), `{id}` (busca por ID) |
| TTL | 10 minutos |
| Serialização | JSON (`GenericJackson2JsonRedisSerializer`) |
| Invalidação | `@CacheEvict(allEntries = true)` em toda escrita |

- **Leitura:** `@Cacheable` em `ProdutoService.listAll()` e `ProdutoService.findById()`.
- **Invalidação:** `save`, `update`, `delete`, `darBaixaEstoque`, `reporEstoque`, `criarPedido` e `cancelarPedido` limpam o cache para evitar dados estale.
- **Consistência JPA:** o fluxo de pedidos lê o produto pelo método `findByIdForUpdate()` (sem cache), garantindo que o estoque seja alterado sobre uma entidade gerenciada pela transação.

Se o Redis não estiver disponível, a aplicação inicia normalmente; o erro só ocorre ao acessar um endpoint cacheado.

## 🔒 Locks Distribuídos

Para evitar **overselling** (duas requisições comprando a mesma última unidade em instâncias diferentes), a criação de pedido adquire um lock por produto no Redis antes de ler/baixar o estoque.

| Item | Estratégia |
| --- | --- |
| Chave | `lock:produto:{id}` |
| Aquisição | `SET chave token NX PX 10000` (`setIfAbsent` com TTL) |
| Espera | Até 3s, tentando a cada 50ms; falha com `400 Bad Request` |
| Liberação | Script Lua condicional (`GET` + `DEL`) só remove se o token for dono |
| Ordem | Chaves ordenadas antes de adquirir (evita deadlock entre pedidos com vários itens) |
| Ciclo de vida | Liberado **após o commit/rollback** via `TransactionSynchronization` |

- Implementação em `RedisLockService` (`executarComLocks`), usada em `PedidoService.criarPedido`.
- O token aleatório por aquisição evita que uma instância libere o lock de outra.
- O TTL funciona como *safety net* caso a aplicação caia antes de liberar.

## 🚦 Rate Limiting

Toda requisição passa pelo `RateLimitFilter` (`OncePerRequestFilter`), que limita o volume por cliente usando um contador atômico no Redis.

| Item | Estratégia |
| --- | --- |
| Chave | `rate:limit:{cliente}` |
| Cliente | `X-Api-Key`, senão 1º IP de `X-Forwarded-For`, senão IP remoto |
| Janela | Fixa de 60s (configurável) |
| Limite | 60 requisições por janela (configurável) |
| Contador | Script Lua `INCR` + `EXPIRE` (atômico) |
| Resposta | `429 Too Many Requests` + header `Retry-After` |
| Headers | `X-RateLimit-Limit`, `X-RateLimit-Remaining` |
| Redis indisponível | *fail-open*: loga aviso e libera a requisição |

Configuração em `application.properties`:

```properties
app.rate-limit.enabled=true
app.rate-limit.limit=60
app.rate-limit.window-seconds=60
```

## ⚠️ Tratamento de Erros

As exceções são capturadas de forma centralizada pelo `GlobalExceptionHandler` (`@RestControllerAdvice`), que padroniza todas as respostas de erro no formato `StandardError`.

| Código | Situação |
| :---: | --- |
| `400 Bad Request` | Violações de Bean Validation, regras de negócio e corpo JSON ausente/malformado |
| `404 Not Found` | Recurso ou rota inexistente |
| `409 Conflict` | Violação de integridade do banco (ex.: nome de produto duplicado) |
| `429 Too Many Requests` | Limite de requisições excedido (rate limiting) |
| `500 Internal Server Error` | Erros inesperados |

---

## 🔮 Melhorias Futuras

### ⚡ Resiliência (Redis)

- ~~Cache de consultas frequentes de produtos.~~ ✅ implementado
- Cache de pedidos (hoje apenas produtos).
- ~~Locks distribuídos para baixas de estoque.~~ ✅ implementado na criação de pedidos
- ~~Rate limiting por cliente via Redis.~~ ✅ implementado

### 📨 Mensageria

- Publicação de eventos de domínio (ex.: `PedidoCriado`, `PedidoCancelado`) em um broker.
- Processamento assíncrono de notificações e integração com outros sistemas.
- Dead Letter Queue (DLQ) para reprocessamento e auditoria de falhas.

---

Desenvolvido com Java 21 e Spring Boot.
