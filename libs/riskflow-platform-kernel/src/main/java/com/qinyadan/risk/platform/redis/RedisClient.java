package com.qinyadan.risk.platform.redis;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.redisson.Redisson;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RLock;
import org.redisson.api.RScript;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Redis platform adapter backed by the Redisson SDK. Business modules must use this adapter instead
 * of a Redis client directly.
 */
public class RedisClient implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(RedisClient.class);

    private transient RedissonClient redisson;
    private final String host;
    private final int port;
    private final String password;
    private final int database;
    private final int timeout;

    public RedisClient(String host, int port, int database, int timeout) {
        this(host, port, null, database, timeout);
    }

    public RedisClient(String host, int port, String password, int database, int timeout) {
        this.host = host;
        this.port = port;
        this.password = password;
        this.database = database;
        this.timeout = timeout;
        initClient();
    }

    private void initClient() {
        Config config = new Config();
        SingleServerConfig server =
                config.useSingleServer()
                        .setAddress("redis://" + host + ":" + port)
                        .setDatabase(database)
                        .setConnectTimeout(timeout)
                        .setTimeout(timeout);
        if (password != null && !password.isBlank()) {
            server.setPassword(password);
        }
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
        if (timeoutMillis <= 0)
            throw new IllegalArgumentException("redis operation timeout must be positive");
        try {
            return bucket(key)
                    .getAsync()
                    .toCompletableFuture()
                    .get(timeoutMillis, TimeUnit.MILLISECONDS);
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
        if (timeoutMillis <= 0)
            throw new IllegalArgumentException("redis operation timeout must be positive");
        try {
            RBucket<String> stringBucket = client().getBucket(key, StringCodec.INSTANCE);
            return stringBucket
                    .getAsync()
                    .toCompletableFuture()
                    .get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("redis string read was interrupted", interrupted);
        } catch (TimeoutException timeoutFailure) {
            throw new IllegalStateException("redis string read timed out", timeoutFailure);
        } catch (ExecutionException executionFailure) {
            throw new IllegalStateException(
                    "redis string read failed", executionFailure.getCause());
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

    /** Atomically increments a counter and assigns its expiry on first consumption. */
    public long incrementWithExpiry(String key, long delta, long ttlSeconds) {
        if (key == null || key.isBlank())
            throw new IllegalArgumentException("counter key must not be blank");
        if (delta <= 0 || ttlSeconds <= 0)
            throw new IllegalArgumentException("counter delta and ttl must be positive");
        String script =
                "local value = redis.call('INCRBY', KEYS[1], ARGV[1]); "
                        + "if value == tonumber(ARGV[1]) then redis.call('EXPIRE', KEYS[1], ARGV[2]); end; return value";
        Number result =
                client().getScript(StringCodec.INSTANCE)
                        .eval(
                                RScript.Mode.READ_WRITE,
                                script,
                                RScript.ReturnType.LONG,
                                List.of(key),
                                delta,
                                ttlSeconds);
        return result.longValue();
    }

    /** Atomically deduplicates and reserves quota for one source operation. */
    public CounterConsumption consumeOnceWithExpiry(
            String counterKey, String dedupeKey, long delta, long ttlSeconds) {
        if (counterKey == null
                || counterKey.isBlank()
                || dedupeKey == null
                || dedupeKey.isBlank()) {
            throw new IllegalArgumentException("quota keys must not be blank");
        }
        if (delta <= 0 || ttlSeconds <= 0)
            throw new IllegalArgumentException("counter delta and ttl must be positive");
        String script =
                "local current = tonumber(redis.call('GET', KEYS[1]) or '0'); "
                        + "if redis.call('EXISTS', KEYS[2]) == 1 then return {0, current}; end; "
                        + "current = redis.call('INCRBY', KEYS[1], ARGV[1]); "
                        + "if current == tonumber(ARGV[1]) then redis.call('EXPIRE', KEYS[1], ARGV[2]); end; "
                        + "redis.call('SET', KEYS[2], '1', 'EX', ARGV[2]); return {1, current}";
        List<?> result =
                client().getScript(StringCodec.INSTANCE)
                        .eval(
                                RScript.Mode.READ_WRITE,
                                script,
                                RScript.ReturnType.LIST,
                                List.of(counterKey, dedupeKey),
                                delta,
                                ttlSeconds);
        return new CounterConsumption(number(result.get(0)) == 1L, number(result.get(1)));
    }

    /** Releases a previously reserved quota unit only when its dedupe marker still exists. */
    public long releaseOnce(String counterKey, String dedupeKey, long delta) {
        if (delta <= 0) throw new IllegalArgumentException("counter delta must be positive");
        String script =
                "if redis.call('DEL', KEYS[2]) == 0 then return tonumber(redis.call('GET', KEYS[1]) or '0'); end; "
                        + "local current = redis.call('DECRBY', KEYS[1], ARGV[1]); "
                        + "if current < 0 then redis.call('SET', KEYS[1], '0'); return 0; end; return current";
        Number result =
                client().getScript(StringCodec.INSTANCE)
                        .eval(
                                RScript.Mode.READ_WRITE,
                                script,
                                RScript.ReturnType.LONG,
                                List.of(counterKey, dedupeKey),
                                delta);
        return result.longValue();
    }

    private static long number(Object value) {
        if (value instanceof Number number) return number.longValue();
        return Long.parseLong(String.valueOf(value));
    }

    public record CounterConsumption(boolean consumed, long value) {}

    public <T> T withLock(String key, long waitMillis, long leaseMillis, Supplier<T> action) {
        if (key == null || key.isBlank())
            throw new IllegalArgumentException("lock key must not be blank");
        if (waitMillis < 0 || leaseMillis <= 0)
            throw new IllegalArgumentException("lock timeout must be positive");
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
