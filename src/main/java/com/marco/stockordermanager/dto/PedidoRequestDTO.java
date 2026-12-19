package com.marco.stockordermanager.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record PedidoRequestDTO(
        @NotEmpty(message = "O pedido deve conter pelo menos um item.")
        List<@NotNull(message = "O item do pedido não pode ser nulo.") @Valid ItemPedidoRequestDTO> itens
) {}
