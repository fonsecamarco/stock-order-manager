package com.marco.stockordermanager;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PedidoFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Fluxo completo: cria pedido, baixa estoque, cancela e estorna")
    void fluxoCompletoDePedido() throws Exception {
        Long produtoId = criarProduto("Teclado Mecânico", "200.00", 10);

        String pedidoJson = """
                {"itens":[{"produtoId":%d,"quantidade":4}]}
                """.formatted(produtoId);

        String pedidoResposta = mockMvc.perform(post("/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CRIADO"))
                .andExpect(jsonPath("$.valorTotal").value(800.00))
                .andReturn().getResponse().getContentAsString();

        Long pedidoId = objectMapper.readTree(pedidoResposta).get("id").asLong();

        mockMvc.perform(get("/produtos/" + produtoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(6));

        mockMvc.perform(put("/pedidos/" + pedidoId + "/cancelar"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/produtos/" + produtoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(10));

        mockMvc.perform(get("/pedidos/" + pedidoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    @Test
    @DisplayName("Deve retornar 400 ao criar pedido com estoque insuficiente")
    void pedidoComEstoqueInsuficienteRetorna400() throws Exception {
        Long produtoId = criarProduto("Mouse Gamer", "100.00", 1);

        String pedidoJson = """
                {"itens":[{"produtoId":%d,"quantidade":5}]}
                """.formatted(produtoId);

        mockMvc.perform(post("/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve retornar StandardError 400 ao criar pedido com item nulo")
    void pedidoComItemNuloRetorna400() throws Exception {
        ResultActions resposta = mockMvc.perform(post("/pedidos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"itens":[null]}
                        """));

        verificarErroDeValidacao(resposta, "/pedidos", "itens[0]: O item do pedido não pode ser nulo.");
    }

    @Test
    @DisplayName("Deve retornar StandardError 400 ao omitir a quantidade da baixa")
    void baixaSemQuantidadeRetorna400() throws Exception {
        Long produtoId = criarProduto("Headset", "150.00", 5);
        String rota = "/produtos/" + produtoId + "/baixa-estoque";

        ResultActions resposta = mockMvc.perform(put(rota));

        verificarErroDeValidacao(resposta, rota, "O parâmetro 'quantidade' é obrigatório.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "2147483648"})
    @DisplayName("Deve retornar StandardError 400 ao informar quantidade que não pode ser convertida")
    void baixaComQuantidadeInvalidaRetorna400(String quantidade) throws Exception {
        Long produtoId = criarProduto("Headset", "150.00", 5);
        String rota = "/produtos/" + produtoId + "/baixa-estoque";

        ResultActions resposta = mockMvc.perform(put(rota).param("quantidade", quantidade));

        verificarErroDeValidacao(resposta, rota, "O parâmetro 'quantidade' tem um formato inválido.");
    }

    @Test
    @DisplayName("Deve retornar 400 ao dar baixa com quantidade negativa")
    void baixaComQuantidadeNegativaRetorna400() throws Exception {
        Long produtoId = criarProduto("Headset", "150.00", 5);

        mockMvc.perform(put("/produtos/" + produtoId + "/baixa-estoque")
                        .param("quantidade", "-3"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve rejeitar preço com três casas decimais no cadastro")
    void cadastroComPrecoDeTresCasasRetorna400() throws Exception {
        ResultActions resposta = mockMvc.perform(post("/produtos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome":"Produto fracionado","preco":0.001,"quantidadeEstoque":1}
                        """));

        verificarErroDeValidacao(resposta, "/produtos",
                "preco: O preço deve ter até 36 dígitos inteiros e 2 casas decimais.");
    }

    @Test
    @DisplayName("Deve rejeitar preço com três casas decimais na atualização")
    void atualizacaoComPrecoDeTresCasasRetorna400() throws Exception {
        Long produtoId = criarProduto("Produto com centavos", "12.34", 5);
        String rota = "/produtos/" + produtoId;

        ResultActions resposta = mockMvc.perform(put(rota)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome":"Produto com centavos","preco":12.345,"quantidadeEstoque":5}
                        """));

        verificarErroDeValidacao(resposta, rota,
                "preco: O preço deve ter até 36 dígitos inteiros e 2 casas decimais.");
        mockMvc.perform(get(rota))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preco").value(12.34));
    }

    @Test
    @DisplayName("Deve aceitar reposição até o limite inteiro e rejeitar uma unidade acima")
    void reposicaoRespeitaLimiteDoEstoque() throws Exception {
        Long produtoId = criarProduto("Produto no limite", "1.00", Integer.MAX_VALUE - 1);
        String rota = "/produtos/" + produtoId + "/repor-estoque";

        mockMvc.perform(put(rota).param("quantidade", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(Integer.MAX_VALUE));

        mockMvc.perform(put(rota).param("quantidade", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("O estoque excederia o limite de 2147483647 unidades."));

        mockMvc.perform(get("/produtos/{id}", produtoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(Integer.MAX_VALUE));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("Deve reverter todos os estornos se um item ultrapassar o limite de estoque")
    void cancelamentoComEstouroReverteEstornos() throws Exception {
        Long primeiroProduto = criarProduto("Primeiro item do estorno", "1.00", 10);
        Long segundoProduto = criarProduto("Item do estorno no limite", "1.00", Integer.MAX_VALUE);

        String pedidoResposta = mockMvc.perform(post("/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itens":[{"produtoId":%d,"quantidade":1},{"produtoId":%d,"quantidade":1}]}
                                """.formatted(primeiroProduto, segundoProduto)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long pedidoId = objectMapper.readTree(pedidoResposta).get("id").asLong();

        mockMvc.perform(put("/produtos/{id}/repor-estoque", segundoProduto).param("quantidade", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(Integer.MAX_VALUE));

        mockMvc.perform(put("/pedidos/{id}/cancelar", pedidoId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("O estoque excederia o limite de 2147483647 unidades."));

        mockMvc.perform(get("/pedidos/{id}", pedidoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CRIADO"));
        mockMvc.perform(get("/produtos/{id}", primeiroProduto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(9));
        mockMvc.perform(get("/produtos/{id}", segundoProduto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeEstoque").value(Integer.MAX_VALUE));
    }

    @Test
    @DisplayName("Deve retornar 400 ao cadastrar produto com nome vazio")
    void cadastroComNomeVazioRetorna400() throws Exception {
        String produtoJson = """
                {"nome":"","preco":10.00,"quantidadeEstoque":1}
                """;

        mockMvc.perform(post("/produtos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve retornar 400 ao cadastrar produto com nome duplicado")
    void cadastroComNomeDuplicadoRetorna400() throws Exception {
        criarProduto("Produto Único", "10.00", 1);

        String produtoJson = """
                {"nome":"Produto Único","preco":20.00,"quantidadeEstoque":2}
                """;

        mockMvc.perform(post("/produtos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve retornar 404 ao buscar produto inexistente")
    void produtoInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/produtos/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Deve expor a documentação OpenAPI")
    void documentacaoOpenApiDisponivel() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Stock Order Manager API"));
    }

    private void verificarErroDeValidacao(ResultActions resposta, String rota, String mensagem) throws Exception {
        resposta.andExpectAll(
                status().isBadRequest(),
                content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON),
                jsonPath("$.timestamp").isString(),
                jsonPath("$.status").value(400),
                jsonPath("$.error").value("Erro de validação"),
                jsonPath("$.message").value(mensagem),
                jsonPath("$.path").value(rota)
        );
    }

    private Long criarProduto(String nome, String preco, int quantidade) throws Exception {
        String produtoJson = """
                {"nome":"%s","preco":%s,"quantidadeEstoque":%d}
                """.formatted(nome, preco, quantidade);

        String resposta = mockMvc.perform(post("/produtos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(resposta).get("id").asLong();
    }
}
