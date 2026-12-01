package com.marco.stockordermanager.dto;

import com.marco.stockordermanager.model.Pedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponseDTO(
        Long id,
        LocalDateTime dataCriacao,
        BigDecimal valorTotal,
        String status,
        List<ItemPedidoResponseDTO> itens
) {

    public static PedidoResponseDTO fromEntity(Pedido pedido) {
        List<ItemPedidoResponseDTO> itens = pedido.getItens().stream()
                .map(ItemPedidoResponseDTO::fromEntity)
                .toList();

        return new PedidoResponseDTO(
                pedido.getId(),
                pedido.getDataCriacao(),
                pedido.getValorTotal(),
                pedido.getStatus().name(),
                itens
        );
    }
}
