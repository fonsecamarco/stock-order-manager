package com.marco.stockordermanager;

import com.marco.stockordermanager.dto.ItemPedidoRequestDTO;
import com.marco.stockordermanager.dto.ItemPedidoResponseDTO;
import com.marco.stockordermanager.dto.PedidoRequestDTO;
import com.marco.stockordermanager.dto.PedidoResponseDTO;
import com.marco.stockordermanager.dto.ProdutoRequestDTO;
import com.marco.stockordermanager.service.PedidoService;
import com.marco.stockordermanager.service.ProdutoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest(properties = {
        "spring.jpa.show-sql=false",
        "spring.datasource.hikari.connection-init-sql=SET statement_timeout = '15s'"
})
@AutoConfigureMockMvc
@Testcontainers
class PedidoConcorrenteIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @DynamicPropertySource
    static void configurarBanco(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private PedidoService pedidoService;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void deveCriarUmUnicoPedidoParaADisputaDaUltimaUnidade() throws Exception {
        Long produtoId = criarProduto("Produto com uma unidade", 1);
        List<Long> pedidosAnteriores = pedidoService.buscarTodos().stream()
                .map(PedidoResponseDTO::id)
                .toList();
        String pedidoJson = """
                {"itens":[{"produtoId":%d,"quantidade":1}]}
                """.formatted(produtoId);
        Callable<Integer> comprar = () -> mockMvc.perform(post("/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson))
                .andReturn().getResponse().getStatus();

        List<Integer> status = executarEmParalelo(produtoId, comprar, comprar);

        assertThat(status).containsExactlyInAnyOrder(201, 400);
        assertThat(pedidoService.buscarTodos())
                .filteredOn(pedido -> !pedidosAnteriores.contains(pedido.id()))
                .singleElement()
                .satisfies(pedido -> {
                    assertThat(pedido.status()).isEqualTo("CRIADO");
                    assertThat(pedido.itens())
                            .extracting(ItemPedidoResponseDTO::produtoId, ItemPedidoResponseDTO::quantidade)
                            .containsExactly(tuple(produtoId, 1));
                });
        assertThat(produtoService.findById(produtoId).quantidadeEstoque()).isZero();
    }

    @Test
    void deveEstornarUmaVezQuandoOMesmoPedidoForCanceladoEmParalelo() throws Exception {
        Long produtoId = criarProduto("Produto de um pedido", 10);
        Long pedidoId = criarPedido(produtoId, 4);

        List<Integer> status = executarEmParalelo(produtoId, () -> cancelar(pedidoId), () -> cancelar(pedidoId));

        assertThat(status).containsExactlyInAnyOrder(200, 400);
        assertThat(pedidoService.buscarPorId(pedidoId).status()).isEqualTo("CANCELADO");
        assertThat(produtoService.findById(produtoId).quantidadeEstoque()).isEqualTo(10);
    }

    @Test
    void deveSomarOsEstornosDePedidosDistintosDoMesmoProduto() throws Exception {
        Long produtoId = criarProduto("Produto de dois pedidos", 10);
        Long primeiroPedido = criarPedido(produtoId, 4);
        Long segundoPedido = criarPedido(produtoId, 3);

        List<Integer> status = executarEmParalelo(
                produtoId, () -> cancelar(primeiroPedido), () -> cancelar(segundoPedido));

        assertThat(status).containsExactly(200, 200);
        assertThat(pedidoService.buscarPorId(primeiroPedido).status()).isEqualTo("CANCELADO");
        assertThat(pedidoService.buscarPorId(segundoPedido).status()).isEqualTo("CANCELADO");
        assertThat(produtoService.findById(produtoId).quantidadeEstoque()).isEqualTo(10);
    }

    private List<Integer> executarEmParalelo(Long produtoId, Callable<Integer> primeira, Callable<Integer> segunda)
            throws Exception {
        try (var executor = Executors.newFixedThreadPool(2);
             var conexao = dataSource.getConnection()) {
            conexao.setAutoCommit(false);
            try (var trava = conexao.prepareStatement("select id from produto where id = ? for update")) {
                trava.setLong(1, produtoId);
                trava.execute();
            }

            var primeiro = executor.submit(primeira);
            var segundo = executor.submit(segunda);
            try {
                // Só libera o produto depois que as duas transações chegarem ao ponto de contenção.
                await().alias("duas transações aguardando travas no PostgreSQL")
                        .atMost(Duration.ofSeconds(10))
                        .until(() -> jdbcTemplate.queryForObject("""
                                select count(*)
                                from pg_stat_activity
                                where datname = current_database() and wait_event_type = 'Lock'
                                """, Integer.class) == 2);
            } finally {
                conexao.rollback();
            }

            return List.of(primeiro.get(10, TimeUnit.SECONDS), segundo.get(10, TimeUnit.SECONDS));
        }
    }

    private int cancelar(Long pedidoId) throws Exception {
        return mockMvc.perform(put("/pedidos/{id}/cancelar", pedidoId)).andReturn().getResponse().getStatus();
    }

    private Long criarProduto(String nome, int estoque) {
        return produtoService.save(new ProdutoRequestDTO(nome, new BigDecimal("12.00"), estoque)).id();
    }

    private Long criarPedido(Long produtoId, int quantidade) {
        return pedidoService.criarPedido(new PedidoRequestDTO(
                List.of(new ItemPedidoRequestDTO(produtoId, quantidade)))).id();
    }
}
