package com.marco.stockordermanager.service;

import com.marco.stockordermanager.exceptions.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class RedisLockService {

    private static final String PREFIXO_CHAVE = "lock:produto:";
    private static final Duration TEMPO_DE_VIDA = Duration.ofSeconds(10);
    private static final Duration TEMPO_DE_ESPERA = Duration.ofSeconds(3);
    private static final long INTERVALO_TENTATIVA_MS = 50;

    private static final DefaultRedisScript<Long> SCRIPT_LIBERAR = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public static String chaveProduto(Long produtoId) {
        return PREFIXO_CHAVE + produtoId;
    }

    public <T> T executarComLocks(Collection<String> chaves, Supplier<T> acao) {
        List<LockAdquirido> adquiridos = new ArrayList<>();

        try {
            for (String chave : chaves.stream().distinct().sorted().toList()) {
                String token = UUID.randomUUID().toString();
                if (!adquirir(chave, token)) {
                    throw new RegraDeNegocioException(
                            "Não foi possível reservar o produto no momento. Tente novamente.");
                }
                adquiridos.add(new LockAdquirido(chave, token));
            }

            return acao.get();
        } finally {
            liberarAposTransacao(adquiridos);
        }
    }

    private boolean adquirir(String chave, String token) {
        long limite = System.currentTimeMillis() + TEMPO_DE_ESPERA.toMillis();

        while (System.currentTimeMillis() < limite) {
            Boolean adquirido = redisTemplate.opsForValue().setIfAbsent(chave, token, TEMPO_DE_VIDA);
            if (Boolean.TRUE.equals(adquirido)) {
                return true;
            }

            try {
                Thread.sleep(INTERVALO_TENTATIVA_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        return false;
    }

    private void liberarAposTransacao(List<LockAdquirido> adquiridos) {
        if (adquiridos.isEmpty()) {
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    liberar(adquiridos);
                }
            });
        } else {
            liberar(adquiridos);
        }
    }

    private void liberar(List<LockAdquirido> adquiridos) {
        for (LockAdquirido lock : adquiridos) {
            redisTemplate.execute(SCRIPT_LIBERAR, List.of(lock.chave()), lock.token());
        }
    }

    private record LockAdquirido(String chave, String token) {
    }
}
