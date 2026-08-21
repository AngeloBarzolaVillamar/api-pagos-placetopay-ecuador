package com.placetopay.payments.infrastructure.placetopay.dto;

import java.util.List;

/**
 * Subscription response from PlacetoPay in the query session response.
 *
 * <p>Contains the tokenized payment method information (token, subtoken,
 * franchise, etc.) as a list of name-value pairs in the {@code instrument} array.
 *
 * @param status subscription status (OK, PENDING, REJECTED, FAILED)
 * @param type subscription type (always "token" for tokenized cards)
 * @param instrument list of name-value pairs with tokenized payment method data
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#query-a-session">PlacetoPay Query Session</a>
 */
public record SubscriptionResponseDto(
    PlacetoPayStatus status,
    String type,
    List<NameValuePairDto> instrument) {}
