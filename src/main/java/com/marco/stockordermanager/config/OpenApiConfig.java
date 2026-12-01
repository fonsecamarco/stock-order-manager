package com.marco.stockordermanager.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Stock Order Manager API",
        version = "1.0",
        description = "API REST para gerenciamento de produtos, controle de estoque e pedidos."))
public class OpenApiConfig {
}
