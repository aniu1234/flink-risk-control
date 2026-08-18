package com.qinyadan.risk.platform.redis;

import org.redisson.Redisson;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.concurrent.TimeUnit;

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
