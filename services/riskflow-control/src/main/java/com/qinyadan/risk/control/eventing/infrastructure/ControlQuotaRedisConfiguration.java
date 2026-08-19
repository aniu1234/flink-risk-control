package com.qinyadan.risk.control.eventing.infrastructure;

import com.qinyadan.risk.platform.redis.RedisClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ControlQuotaRedisConfiguration {
    @Bean(destroyMethod = "close")
    public RedisClient controlQuotaRedisClient(
            @Value("${spring.redis.host:localhost}") String host,
            @Value("${spring.redis.port:6379}") int port,
            @Value("${spring.redis.password:}") String password,
            @Value("${riskflow.quota.redis-database:2}") int database,
            @Value("${riskflow.quota.redis-timeout-ms:1000}") int timeoutMillis) {
        return new RedisClient(host, port, password, database, timeoutMillis);
    }
}
