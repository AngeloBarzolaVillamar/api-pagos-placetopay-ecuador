package com.placetopay.payments.test;

import com.placetopay.payments.domain.gateway.IdempotencyPort;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * In-memory implementation of {@link IdempotencyPort} for tests.
 *
 * <p>Activated under the {@code test} and {@code testcontainers} profiles, where
 * Redis autoconfiguration is excluded. Uses a {@link ConcurrentHashMap} with
 * manual TTL tracking to simulate Redis SETNX behavior.
 */
@Component
@Profile({"test", "testcontainers", "testcontainers-amqp"})
public class InMemoryIdempotencyAdapter implements IdempotencyPort {

  private final Map<String, Long> locks = new ConcurrentHashMap<>();

  @Override
  public boolean tryAcquire(String key, Duration ttl) {
    long now = System.currentTimeMillis();
    long expiresAt = now + ttl.toMillis();

    // Clean expired entry if present
    Long existing = locks.get(key);
    if (existing != null && existing < now) {
      locks.remove(key, existing);
    }

    return locks.putIfAbsent(key, expiresAt) == null;
  }

  @Override
  public void release(String key) {
    locks.remove(key);
  }

  /** Clears all in-memory locks. For test setup only. */
  public void clear() {
    locks.clear();
  }
}
