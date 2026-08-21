package com.placetopay.payments.api.dto;

/**
 * Response body for POST /api/v1/auth/login.
 *
 * @param token the JWT bearer token to use in authenticated requests
 * @param tokenType always "Bearer"
 * @param expiresIn seconds until the token expires
 */
public record LoginApiResponse(String token, String tokenType, long expiresIn) {}
