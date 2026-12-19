# AGENTS.md — Guia de trabalho do repositório

- **Projeto** — Stock Order Manager, API de portfólio para catálogo, estoque e pedidos.
- **Stack** — Java 21, Spring Boot 3.4.x, Spring Data JPA, Bean Validation, Lombok, PostgreSQL, Flyway e springdoc-openapi.
- **Pacote base** — `com.marco.stockordermanager`.

## 1. Perfil do desenvolvedor

- O desenvolvedor está se preparando para vagas de **Desenvolvedor Java Júnior**. Escreva código que ele consiga revisar, explicar em uma entrevista e manter depois.
- Prefira implementações simples e legíveis, seguindo os padrões do projeto. Explique alternativas quando a escolha tiver efeito relevante no comportamento ou na manutenção.

## 2. Como apresentar o trabalho

- Ao concluir a tarefa, resuma **o que mudou**, **por que** e **como foi verificado**. Informe verificações que ficaram pendentes e o motivo.
- Explique o conceito técnico quando ele ajudar a entender a decisão. Em uma correção de concorrência, por exemplo, explique o que a trava protege e em qual transação ela é adquirida. Para ajustes simples, basta um resumo breve.

## 3. Arquitetura

O fluxo de chamadas é `Controller → Service → Repository`. Os DTOs definem o contrato HTTP, e as entidades JPA representam os dados usados pelo domínio e pela persistência.

- **Controller** — Recebe e valida a entrada HTTP, delega ao service e monta a resposta. Regras de negócio ficam no service, e acesso direto ao repository fica fora do controller.
- **Service** — Aplica regras de negócio, coordena operações e delimita transações. Métodos chamados pelo controller devolvem DTOs quando há corpo de resposta. Entidades podem circular entre serviços em operações internas.
- **Repository** — Encapsula o acesso ao banco via Spring Data JPA. Use métodos derivados quando expressarem bem a consulta e consultas explícitas quando o caso exigir.
- **DTOs e modelos** — Use `record` para os DTOs e mantenha as entidades JPA fora do contrato HTTP. Use `fromEntity` nos DTOs de resposta para seguir o padrão do projeto. Mantenha a criação de entidades no service quando ela envolver regras de negócio.

## 4. Validação, erros e integridade

- Valide formato, campos obrigatórios e limites de entrada com Bean Validation. Verifique no service as regras que dependem do estado, como saldo de estoque ou status do pedido.
- Use exceções de domínio e o `GlobalExceptionHandler` para padronizar respostas de erro.
- Use injeção por construtor. Prefira `@RequiredArgsConstructor` onde seguir o padrão existente.
- Delimite com `@Transactional` as operações de negócio que precisam ser atômicas. Em mudanças de estoque, considere o efeito de falhas, repetições e requisições concorrentes.
- Mantenha a aquisição das travas de produtos em ordem de ID nas operações que mexem no estoque de vários itens.
- Use migrações versionadas em `src/main/resources/db/migration` para alterações de esquema. O Flyway aplica as migrações e o Hibernate valida o esquema.
- Preserve rotas, verbos HTTP, formato das respostas e códigos de status existentes. Quando a tarefa autorizar uma correção de contrato, cubra o comportamento esperado com testes e atualize a documentação afetada.

## 5. Escopo e estilo

- Mantenha o diff focado no objetivo da tarefa. Reaproveite a lógica existente quando ela mantiver o comportamento correto.
- Preserve as convenções do projeto, incluindo indentação de quatro espaços e o idioma dos identificadores. Separe refatorações independentes quando fizerem parte do trabalho autorizado.

## 6. Verificação

- Durante a implementação, execute os testes relevantes. Ao concluir mudanças de código ou build, rode `sh ./mvnw -B verify` no Linux ou macOS, ou `.\mvnw.cmd -B verify` no PowerShell. O ciclo compila, roda os testes e empacota a aplicação.
- Para alterações exclusivamente textuais, revise o diff e confira os links e comandos afetados.
- O perfil `test` usa H2 nos testes de contexto e do fluxo de pedidos. A concorrência e a demo são verificadas com PostgreSQL via Testcontainers e exigem Docker em execução.
- O JaCoCo gera o relatório local em `target/site/jacoco/index.html`. O CI disponibiliza o artefato `jacoco-coverage` e calcula o badge de cobertura de linhas a partir do relatório em pushes para `main`.

## 7. README

Atualize o README junto com a mudança quando ela afetar o contrato da API, a execução, os comandos de teste, a arquitetura descrita ou uma regra de negócio documentada. Mudanças internas que preservam essas informações podem ser explicadas no commit.

Mantenha a demo pública em modo de consulta pelo perfil `demo`, com dados fictícios. Use `.env.example` como referência para as credenciais locais do Docker Compose e mantenha o `.env` fora do Git.

## 8. Commits atômicos

- Quando a tarefa incluir commits, agrupe as alterações por objetivo. Cada commit deve se sustentar sozinho e passar nas verificações aplicáveis.
- Coloque a correção e o teste de regressão correspondente no mesmo commit. Uma preparação pode entrar antes se tiver um objetivo próprio e for verificável de forma independente.
- Use o padrão de mensagens do histórico, como `fix(stock)`, `test(integration)` e `docs`. Confira o diff preparado para cada commit e preserve alterações locais do desenvolvedor.

## 9. Autonomia do agente

- Dentro do escopo autorizado, investigue, implemente, teste e resolva falhas recuperáveis. Tome decisões reversíveis de rotina e registre na entrega as que afetam a revisão.
- Peça uma decisão quando for necessário ampliar materialmente o escopo, quebrar um contrato sem autorização prévia ou executar uma ação destrutiva. Continue o trabalho que puder avançar de forma independente.
- Faça push ou publique somente com autorização do desenvolvedor.
