# Stock Order Manager 📦

**[Demo pública no Swagger](https://stock-api-production-663783e1.up.railway.app/swagger-ui.html)** · Somente consultas a produtos e pedidos fictícios.

API REST em Java 21 e Spring Boot para gerenciar catálogo, estoque e pedidos com PostgreSQL.

Na demo, execute `GET /produtos` para ver o catálogo e `GET /pedidos` para explorar um pedido criado e outro cancelado.

[![CI](https://github.com/fonsecamarco/stock-order-manager/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/fonsecamarco/stock-order-manager/actions/workflows/ci.yml)
[![Cobertura de linhas JaCoCo](https://raw.githubusercontent.com/fonsecamarco/stock-order-manager/refs/heads/codex/coverage-badge/coverage.svg)](#testes-e-cobertura)

## Execute com um comando

Com Docker e Docker Compose em execução, rode na raiz do repositório.

```bash
docker compose up --build
```

O Compose sobe o PostgreSQL 15 e inicia a API quando o banco aceita conexões. O Flyway aplica as [migrações versionadas](src/main/resources/db/migration), e o Hibernate valida o esquema. [Swagger local](http://localhost:8080/swagger-ui.html) · [OpenAPI JSON](http://localhost:8080/v3/api-docs)

Para encerrar, pressione Ctrl+C e rode `docker compose down`. Os dados ficam no volume `postgres_data`.

Para personalizar as credenciais locais, copie [`.env.example`](.env.example) para `.env` e edite as variáveis antes de iniciar o Compose. Se o volume do PostgreSQL já estiver inicializado, use as credenciais que foram configuradas nele.

<details>
<summary>Adotar o Flyway em um banco já existente</summary>

Para reaproveitar um banco criado pelo Hibernate, confirme que o esquema corresponde à [migração inicial V1](src/main/resources/db/migration/V1__initial_schema.sql). Defina `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` no ambiente da API na primeira inicialização. Em Bash com Compose, use `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true docker compose up --build`. No PowerShell, defina `$env:SPRING_FLYWAY_BASELINE_ON_MIGRATE = 'true'` antes de rodar o Compose.

O Flyway registra a versão 1 e preserva os dados existentes. Depois que o registro for criado, remova a variável e volte ao comando habitual. Bancos vazios aplicam a V1 automaticamente.

</details>

<details>
<summary>Executar a API pelo Maven</summary>

Com JDK 21, suba apenas o banco com `docker compose up -d postgres` e rode `./mvnw spring-boot:run`. No PowerShell, use `.\mvnw.cmd spring-boot:run`.

A conexão padrão usa `localhost:5432/stock_db`. Para usar credenciais personalizadas, exporte `DB_USERNAME` e `DB_PASSWORD` no terminal antes de iniciar o Maven. Defina `DB_URL` se mudar o endereço do banco. O Compose lê o arquivo `.env` automaticamente.

</details>

## Swagger da demo

![Swagger da demo com os endpoints de produtos, estoque e pedidos](docs/swagger-demo.png)

## Principais endpoints

| Endpoint | Regra de negócio |
| --- | --- |
| `GET /produtos`, `GET /produtos/{id}` | Listam produtos ou consultam um produto com seu preço e saldo em estoque. |
| `POST /produtos`, `PUT /produtos/{id}` | Cadastram ou atualizam um produto com nome único, preço positivo de até duas casas decimais e estoque a partir de zero. |
| `DELETE /produtos/{id}` | Exclui um produto e retorna `204`. Retorna `404` se o produto não existir e `409` se ele estiver vinculado a um pedido. |
| `PUT /produtos/{id}/baixa-estoque` | Exige o parâmetro `quantidade` maior que zero e saldo suficiente. |
| `PUT /produtos/{id}/repor-estoque` | Exige o parâmetro `quantidade` maior que zero e limita o saldo a 2.147.483.647 unidades. |
| `GET /pedidos`, `GET /pedidos/{id}` | Listam pedidos ou consultam um pedido com status, itens e valor total. |
| `POST /pedidos` | Exige pelo menos um item, com quantidade positiva e estoque suficiente. Baixa o estoque e registra o preço unitário da venda na mesma transação. |
| `PUT /pedidos/{id}/cancelar` | Devolve os itens ao estoque e altera o status para `CANCELADO`. Um pedido só pode ser cancelado uma vez. |

## Concorrência no estoque

O cancelamento trava o pedido antes de consultar seu status. Em seguida, trava os produtos em ordem de ID e usa o saldo lido sob a trava para aplicar cada estorno. Se um estorno ultrapassar o limite de estoque, a transação reverte toda a operação.

Os testes usam PostgreSQL 15 via Testcontainers para verificar o resultado quando duas transações disputam as travas. [PedidoConcorrenteIntegrationTest](src/test/java/com/marco/stockordermanager/PedidoConcorrenteIntegrationTest.java)

- Na **compra da última unidade**, uma requisição retorna `201` e a outra retorna `400`. Um único pedido é gravado e o estoque fica em zero.
- Ao **cancelar o mesmo pedido**, uma requisição retorna `200` e a outra retorna `400`. O estoque é estornado uma vez.
- Ao **cancelar pedidos diferentes com o mesmo produto**, ambas retornam `200` e o estoque recebe os dois estornos.

## Testes e cobertura

Com JDK 21 e Docker em execução, rode a suíte unitária e de integração. O perfil `test` usa H2 para validar o contexto e o fluxo de pedidos. Os testes de concorrência e da demo usam PostgreSQL via Testcontainers e aplicam as migrações do Flyway. O teste da demo também verifica a inicialização dos dados fictícios.

```bash
./mvnw -B verify
```

No PowerShell, use `.\mvnw.cmd -B verify`. O JaCoCo gera o relatório em `target/site/jacoco/index.html`.

O [workflow de CI](.github/workflows/ci.yml) executa a suíte em pushes para `main` e em pull requests. Na seção **Artifacts** de uma execução bem-sucedida, baixe `jacoco-coverage`, extraia o ZIP e abra `index.html`. O CI publica o badge com a cobertura de linhas calculada pelo JaCoCo nas execuções de push para `main`.

## Arquitetura e escopo

```mermaid
flowchart LR
    Controller --> Service --> Repository --> PostgreSQL[(PostgreSQL)]
```

Os DTOs definem o contrato HTTP. Os services aplicam as regras de negócio e delimitam as transações. A autenticação JWT está fora do escopo do projeto.
