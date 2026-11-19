package com.marco.stockordermanager.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {

    private StringRedisTemplate redisTemplate;
    private RateLimitFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private MockFilterChain chain;

    @BeforeEach
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        filter = new RateLimitFilter(redisTemplate, new ObjectMapper().findAndRegisterModules());
        ReflectionTestUtils.setField(filter, "habilitado", true);
        ReflectionTestUtils.setField(filter, "limite", 60L);
        ReflectionTestUtils.setField(filter, "janelaSegundos", 60L);

        request = new MockHttpServletRequest("GET", "/produtos");
        request.setRemoteAddr("127.0.0.1");
        response = new MockHttpServletResponse();
        chain = new MockFilterChain();
    }

    @Test
    @DisplayName("Deve liberar a requisição quando estiver dentro do limite")
    void deveLiberarRequisicaoDentroDoLimite() throws Exception {
        doReturn(1L).when(redisTemplate).execute(any(), anyList(), any());

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
        assertEquals("60", response.getHeader("X-RateLimit-Limit"));
        assertEquals("59", response.getHeader("X-RateLimit-Remaining"));
    }

    @Test
    @DisplayName("Deve retornar 429 quando o limite for excedido")
    void deveRetornar429QuandoLimiteExcedido() throws Exception {
        doReturn(61L).when(redisTemplate).execute(any(), anyList(), any());

        filter.doFilter(request, response, chain);

        assertEquals(429, response.getStatus());
        assertNull(chain.getRequest());
        assertEquals("0", response.getHeader("X-RateLimit-Remaining"));
        assertTrue(response.getContentAsString().contains("Muitas requisi"));
    }

    @Test
    @DisplayName("Deve liberar a requisição quando o Redis estiver indisponível")
    void deveLiberarQuandoRedisFalhar() throws Exception {
        doThrow(new RuntimeException("redis indisponível")).when(redisTemplate).execute(any(), anyList(), any());

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }
}
