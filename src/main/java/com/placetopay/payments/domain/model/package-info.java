/**
 * Domain model — entities, value objects, and enums for the payment domain.
 *
 * <p>This package contains pure business concepts with no dependencies on
 * infrastructure (no Spring, no JPA, no JSON libraries). All types are
 * immutable Java records or enums.
 *
 * <p>Key types:
 * <ul>
 *   <li>{@link com.placetopay.payments.domain.model.PaymentSession} — aggregate root
 *   <li>{@link com.placetopay.payments.domain.model.Transaction} — entity within PaymentSession
 *   <li>{@link com.placetopay.payments.domain.model.PaymentStatus} — status enum
 *   <li>{@link com.placetopay.payments.domain.model.SessionType} — session type enum
 *   <li>{@link com.placetopay.payments.domain.model.Money} — currency + total value object
 *   <li>{@link com.placetopay.payments.domain.model.Person} — buyer/payer value object
 *   <li>{@link com.placetopay.payments.domain.model.Amount} — transaction amount with conversion
 * </ul>
 */
package com.placetopay.payments.domain.model;
