package com.qinyadan.risk.platform.redis;

import org.redisson.Redisson;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.client.codec.StringCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Redis platform adapter backed by the Redisson SDK.
 * Business modules must use this adapter instead of a Redis client directly.
 */
public class RedisClient implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(RedisClient.class);

    private transient RedissonClient redisson;
    private final String host;
    private final int port;
    private final int database;
    private final int timeout;

    public RedisClient(String host, int port, int database, int timeout) {
        this.host = host;
        this.port = port;
        this.database = database;
        this.timeout = timeout;
        initClient();
    }

    private void initClient() {
        Config config = new Config();
        config.useSingleServer()
                .setAddress("redis://" + host + ":" + port)
                .setDatabase(database)
                .setConnectTimeout(timeout)
                .setTimeout(timeout);
        this.redisson = Redisson.create(config);
        logger.info("Redisson SDK client initialized: {}:{}, database={}", host, port, database);
    }

    private RedissonClient client() {
        if (redisson == null || redisson.isShutdown()) {
            initClient();
        }
        return redisson;
    }

    public void set(String key, String value) {
        bucket(key).set(value);
    }

    public void setWithTTL(String key, String value, long ttlSeconds) {
        bucket(key).set(value, ttlSeconds, TimeUnit.SECONDS);
    }

    public String get(String key) {
        return bucket(key).get();
    }

    public String get(String key, long timeoutMillis) {
        if (timeoutMillis <= 0) throw new IllegalArgumentException("redis operation timeout must be positive");
        try {
            return bucket(key).getAsync().toCompletableFuture().get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("redis read was interrupted", interrupted);
        } catch (TimeoutException timeoutFailure) {
            throw new IllegalStateException("redis read timed out", timeoutFailure);
        } catch (ExecutionException executionFailure) {
            throw new IllegalStateException("redis read failed", executionFailure.getCause());
        }
    }

    public String getString(String key, long timeoutMillis) {
        if (timeoutMillis <= 0) throw new IllegalArgumentException("redis operation timeout must be positive");
        try {
            RBucket<String> stringBucket = client().getBucket(key, StringCodec.INSTANCE);
            return stringBucket.getAsync().toCompletableFuture().get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("redis string read was interrupted", interrupted);
        } catch (TimeoutException timeoutFailure) {
            throw new IllegalStateException("redis string read timed out", timeoutFailure);
        } catch (ExecutionException executionFailure) {
            throw new IllegalStateException("redis string read failed", executionFailure.getCause());
        }
    }

    public void delete(String key) {
        bucket(key).delete();
    }

    public boolean exists(String key) {
        return bucket(key).isExists();
    }

    public long getTTL(String key) {
        long ttlMillis = bucket(key).remainTimeToLive();
        return ttlMillis < 0 ? ttlMillis : TimeUnit.MILLISECONDS.toSeconds(ttlMillis);
    }

    public void increment(String key, long delta) {
        RAtomicLong counter = client().getAtomicLong(key);
        counter.addAndGet(delta);
    }

    public <T> T withLock(String key, long waitMillis, long leaseMillis, Supplier<T> action) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("lock key must not be blank");
        if (waitMillis < 0 || leaseMillis <= 0) throw new IllegalArgumentException("lock timeout must be positive");
        if (action == null) throw new IllegalArgumentException("lock action must not be null");
        RLock lock = client().getLock(key);
        boolean acquired;
        try {
            acquired = lock.tryLock(waitMillis, leaseMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("redis lock acquisition was interrupted", interrupted);
        }
        if (!acquired) throw new IllegalStateException("redis lock acquisition timed out");
        try {
            return action.get();
        } finally {
            if (lock.isHeldByCurrentThread()) lock.unlock();
        }
    }

    private RBucket<String> bucket(String key) {
        return client().getBucket(key);
    }

    public void close() {
        if (redisson != null && !redisson.isShutdown()) {
            redisson.shutdown();
            logger.info("Redisson SDK client closed");
        }
    }
}
