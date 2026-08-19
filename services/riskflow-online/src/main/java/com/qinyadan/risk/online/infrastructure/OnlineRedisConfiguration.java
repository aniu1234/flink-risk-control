package com.qinyadan.risk.online.infrastructure;

import com.qinyadan.risk.platform.redis.RedisClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OnlineRedisConfiguration {
    @Bean(destroyMethod = "close")
    public RedisClient onlineRedisClient(
            @Value("${riskflow.idempotency.redis-host:localhost}") String redisHost,
            @Value("${riskflow.idempotency.redis-port:6379}") int redisPort,
            @Value("${riskflow.idempotency.redis-password:}") String redisPassword,
            @Value("${riskflow.idempotency.redis-database:1}") int redisDatabase,
            @Value("${riskflow.idempotency.redis-timeout-ms:1000}") int redisTimeoutMillis) {
        return new RedisClient(
                redisHost, redisPort, redisPassword, redisDatabase, redisTimeoutMillis);
    }
}
