package com.marco.stockordermanager.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.marco.stockordermanager.exceptions.StandardError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final DefaultRedisScript<Long> SCRIPT_CONTAR = new DefaultRedisScript<>(
            "local atual = redis.call('INCR', KEYS[1]) "
                    + "if atual == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end "
                    + "return atual",
            Long.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.rate-limit.enabled:true}")
    private boolean habilitado;

    @Value("${app.rate-limit.limit:60}")
    private long limite;

    @Value("${app.rate-limit.window-seconds:60}")
    private long janelaSegundos;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!habilitado) {
            filterChain.doFilter(request, response);
            return;
        }

        String cliente = identificarCliente(request);
        long contagem;

        try {
            Long resultado = redisTemplate.execute(
                    SCRIPT_CONTAR,
                    List.of("rate:limit:" + cliente),
                    String.valueOf(janelaSegundos));
            contagem = resultado == null ? 0 : resultado;
        } catch (Exception e) {
            log.warn("Rate limit indisponível no Redis; liberando a requisição.", e);
            filterChain.doFilter(request, response);
            return;
        }

        response.setHeader("X-RateLimit-Limit", String.valueOf(limite));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, limite - contagem)));

        if (contagem > limite) {
            response.setIntHeader("Retry-After", (int) janelaSegundos);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            StandardError erro = new StandardError(
                    Instant.now(),
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    "Limite de requisições excedido",
                    "Muitas requisições. Tente novamente em " + janelaSegundos + " segundos.",
                    request.getRequestURI());

            objectMapper.writeValue(response.getWriter(), erro);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String identificarCliente(HttpServletRequest request) {
        String apiKey = request.getHeader("X-Api-Key");
        if (apiKey != null && !apiKey.isBlank()) {
            return apiKey;
        }

        String encaminhado = request.getHeader("X-Forwarded-For");
        if (encaminhado != null && !encaminhado.isBlank()) {
            return encaminhado.split(",")[0].trim();
        }

        return request.getRemoteAddr();
    }
}
