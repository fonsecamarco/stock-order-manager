package com.marco.stockordermanager;

import com.marco.stockordermanager.dto.ItemPedidoRequestDTO;
import com.marco.stockordermanager.dto.PedidoRequestDTO;
import com.marco.stockordermanager.dto.ProdutoRequestDTO;
import com.marco.stockordermanager.service.PedidoService;
import com.marco.stockordermanager.service.ProdutoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create",
        "spring.jpa.show-sql=false",
        "spring.datasource.hikari.connection-init-sql=SET statement_timeout = '15s'"
})
@AutoConfigureMockMvc
@Testcontainers
class CancelamentoConcorrenteIntegrationTest {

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
    void deveEstornarUmaVezQuandoOMesmoPedidoForCanceladoEmParalelo() throws Exception {
        Long produtoId = criarProduto("Produto de um pedido");
        Long pedidoId = criarPedido(produtoId, 4);

        List<Integer> status = cancelarEmParalelo(produtoId, pedidoId, pedidoId);

        assertThat(status).containsExactlyInAnyOrder(200, 400);
        assertThat(pedidoService.buscarPorId(pedidoId).status()).isEqualTo("CANCELADO");
        assertThat(produtoService.findById(produtoId).quantidadeEstoque()).isEqualTo(10);
    }

    @Test
    void deveSomarOsEstornosDePedidosDistintosDoMesmoProduto() throws Exception {
        Long produtoId = criarProduto("Produto de dois pedidos");
        Long primeiroPedido = criarPedido(produtoId, 4);
        Long segundoPedido = criarPedido(produtoId, 3);

        List<Integer> status = cancelarEmParalelo(produtoId, primeiroPedido, segundoPedido);

        assertThat(status).containsExactly(200, 200);
        assertThat(pedidoService.buscarPorId(primeiroPedido).status()).isEqualTo("CANCELADO");
        assertThat(pedidoService.buscarPorId(segundoPedido).status()).isEqualTo("CANCELADO");
        assertThat(produtoService.findById(produtoId).quantidadeEstoque()).isEqualTo(10);
    }

    private List<Integer> cancelarEmParalelo(Long produtoId, Long primeiroPedido, Long segundoPedido)
            throws Exception {
        try (var executor = Executors.newFixedThreadPool(2);
             var conexao = dataSource.getConnection()) {
            conexao.setAutoCommit(false);
            try (var trava = conexao.prepareStatement("select id from produto where id = ? for update")) {
                trava.setLong(1, produtoId);
                trava.execute();
            }

            var primeiro = executor.submit(() -> cancelar(primeiroPedido));
            var segundo = executor.submit(() -> cancelar(segundoPedido));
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

    private Long criarProduto(String nome) {
        return produtoService.save(new ProdutoRequestDTO(nome, new BigDecimal("12.00"), 10)).id();
    }

    private Long criarPedido(Long produtoId, int quantidade) {
        return pedidoService.criarPedido(new PedidoRequestDTO(
                List.of(new ItemPedidoRequestDTO(produtoId, quantidade)))).id();
    }
}
