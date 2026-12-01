package com.marco.stockordermanager;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
    @DisplayName("Deve retornar 400 ao dar baixa com quantidade negativa")
    void baixaComQuantidadeNegativaRetorna400() throws Exception {
        Long produtoId = criarProduto("Headset", "150.00", 5);

        mockMvc.perform(put("/produtos/" + produtoId + "/baixa-estoque")
                        .param("quantidade", "-3"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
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
