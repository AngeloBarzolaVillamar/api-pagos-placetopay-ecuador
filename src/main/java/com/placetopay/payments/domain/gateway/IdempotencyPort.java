package com.placetopay.payments.domain.gateway;

import java.time.Duration;

/**
 * Domain port for idempotency control via distributed lock.
 *
 * <p>Abstracts the idempotency mechanism (Redis SETNX in production, in-memory
 * in tests) so use cases depend on this interface, not on the concrete implementation.
 *
 * <p>The lock is acquired before creating a payment session to prevent duplicate
 * submissions with the same merchant reference. On gateway failure, the lock is
 * released so the client can retry.
 */
public interface IdempotencyPort {

  /**
   * Attempts to acquire an idempotency lock for the given key.
   *
   * <p>Implements SETNX semantics: returns {@code true} if the lock was acquired
   * (key did not exist), {@code false} if the key already exists (duplicate request).
   *
   * @param key the idempotency key (typically the merchant reference)
   * @param ttl time-to-live for the lock; auto-expires after this duration
   * @return {@code true} if the lock was acquired, {@code false} if already held
   */
  boolean tryAcquire(String key, Duration ttl);

  /**
   * Releases the idempotency lock for the given key.
   *
   * <p>Called when the operation fails (e.g. gateway rejection) so the client
   * can retry with the same reference.
   *
   * @param key the idempotency key to release
   */
  void release(String key);
}
