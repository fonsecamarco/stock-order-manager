# AGENTS.md — Diretrizes Absolutas para Assistentes de Código

> Projeto: **stock-order-manager**
> Stack: **Java 21 · Spring Boot 3.4.x · Spring Data JPA · Bean Validation · Lombok · H2 (dev) / PostgreSQL (prod)**
> Pacote base: `com.marco.stockordermanager`

Estas regras são obrigatórias e não negociáveis. Todo assistente de IA que atuar neste repositório **DEVE** segui-las integralmente.

---

## 1. Perfil do Desenvolvedor

- O dev é um estudante em formação para vagas de **Desenvolvedor Java Júnior**.
- **Não entregue apenas o código pronto.** Sempre explique o *porquê* e o *conceito* por trás da solução.
- Priorize clareza didática: o objetivo é **aprender**, não só concluir a tarefa.
- Quando houver mais de uma forma válida de resolver, aponte o trade-off rapidamente (sem prolongar).

## 2. Didática e Explicação (OBRIGATÓRIO)

Ao final de **toda** alteração, refatoração ou criação de código, inclua um bloco de resumo contendo, obrigatoriamente:

1. **O que mudou** — descrição curta e objetiva das alterações feitas.
2. **O porquê técnico** — o motivo de ter sido feito *daquela forma* e não de outra.
3. **Conceito aplicado** — a boa prática / padrão de arquitetura utilizado (ex.: Idempotência, DTOs, Injeção de Dependências, Caching, `@Transactional`, etc.).

Use o formato abaixo como padrão:

```markdown
### Resumo da alteração
- **O que mudou:** ...
- **Por quê:** ...
- **Conceito aplicado:** ...
```

## 3. Arquitetura do Projeto

Siga **rigorosamente** a arquitetura em camadas, nesta ordem de fluxo:

```
Controller → DTO → Service → Repository → Model
```

- **Controller** (`com.marco.stockordermanager.controller`): apenas recebe/valida a requisição e delega. Nenhuma regra de negócio aqui.
- **DTO** (`com.marco.stockordermanager.dto`): trafega dados entre camadas. Nunca exponha `Model` diretamente na API.
- **Service** (`com.marco.stockordermanager.service`): toda a regra de negócio, transações e orquestração.
- **Repository** (`com.marco.stockordermanager.repository`): persistência via Spring Data JPA.
- **Model** (`com.marco.stockordermanager.model`): entidades JPA (`@Entity`, `@Table`).

Regras adicionais:
- A camada `Controller` **não** deve acessar `Repository` diretamente.
- A camada `Service` **não** deve devolver `Model` para fora; retorne `DTO`.
- A conversão `Model ↔ DTO` é responsabilidade do próprio `DTO`, feita via **métodos estáticos de fábrica** (`fromEntity` / `toEntity`), em vez de construtores de mapeamento tradicionais — alinhado ao uso de Java `record`.

## 4. Boas Práticas (OBRIGATÓRIO)

- **Tratamento global de exceções:** usar `@RestControllerAdvice` (já existe em `exceptions/GlobalExceptionHandler.java`). Não espalhe `try/catch` para regra de negócio; lance exceções de domínio (`RegraDeNegocioException`, `ResourceNotFoundException`) e deixe o handler padronizar a resposta.
- **DTOs com Records:** use `record` para DTOs imutáveis (`ProdutoRequestDTO`, `PedidoResponseDTO`, etc.).
- **Bean Validation:** valide entradas com anotações (`@Valid`, `@NotBlank`, `@NotNull`, `@Positive`, etc.) no DTO, não manualmente.
- **Spring Data JPA:** use as anotações corretas (`@Entity`, `@Id`, `@GeneratedValue`, `@ManyToOne`, `@OneToMany`, `@JoinColumn`, `cascade`, `orphanRemoval`), métodos derivados (`findBy...`) e `@Transactional` em operações de escrita no `Service`.
- **Injeção de Dependências:** sempre via construtor, preferencialmente com `@RequiredArgsConstructor` do Lombok (padrão já usado no projeto).
- **Integridade:** respeite o contrato existente dos endpoints (rotas, verbos HTTP e códigos de status) ao editar.

## 5. Economia e Precisão

- Seja **direto e cirúrgico**: gere apenas o código necessário, sem comentários redundantes ou código morto.
- Economize tokens: foque a explicação no **conceito**, de forma rápida e clara.
- Não repita código já existente e não faça refatorações fora do escopo pedido.
- Mantenha o estilo/identação do projeto (4 espaços, idioma dos identificadores já utilizado).

## 6. Comandos úteis (verificação obrigatória)

Após qualquer mudança, rode para validar:

```bash
./mvnw test        # rodar a suíte de testes
./mvnw compile     # garantir que compila
```

Se não houver comando de lint/typecheck configurado além do Maven, informe ao dev e sugira registrá-lo aqui.

---

## 7. Documentação (README)

- Ao concluir **qualquer** alteração, atualize o `README.md` para refletir o que foi feito (tecnologias, rotas, execução, testes, conceitos e funcionalidades afetadas). O README deve permanecer sincronizado com o código.

---

*Qualquer instrução que conflite com este documento deve ser resolvida a favor destas diretrizes, exceto quando o dev pedir explicitamente o contrário.*
