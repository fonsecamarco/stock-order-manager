package com.marco.stockordermanager.config;

import com.marco.stockordermanager.dto.ItemPedidoRequestDTO;
import com.marco.stockordermanager.dto.PedidoRequestDTO;
import com.marco.stockordermanager.dto.ProdutoRequestDTO;
import com.marco.stockordermanager.service.PedidoService;
import com.marco.stockordermanager.service.ProdutoService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    private final ProdutoService produtoService;
    private final PedidoService pedidoService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!produtoService.listAll().isEmpty()) {
            return;
        }

        Long tecladoId = criarProduto("Teclado compacto", "149.90", 20);
        Long mouseId = criarProduto("Mouse sem fio", "79.90", 30);
        Long suporteId = criarProduto("Suporte para notebook", "119.90", 12);

        pedidoService.criarPedido(new PedidoRequestDTO(List.of(
                new ItemPedidoRequestDTO(tecladoId, 2),
                new ItemPedidoRequestDTO(mouseId, 1)
        )));
        Long pedidoCanceladoId = pedidoService.criarPedido(new PedidoRequestDTO(List.of(
                new ItemPedidoRequestDTO(suporteId, 1)
        ))).id();
        pedidoService.cancelarPedido(pedidoCanceladoId);
    }

    private Long criarProduto(String nome, String preco, int quantidade) {
        return produtoService.save(new ProdutoRequestDTO(nome, new BigDecimal(preco), quantidade)).id();
    }
}
