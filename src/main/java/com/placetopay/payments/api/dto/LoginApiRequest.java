package com.placetopay.payments.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/v1/auth/login.
 *
 * @param username the username credential
 * @param password the password credential
 */
public record LoginApiRequest(
    @NotBlank(message = "username must not be blank") String username,
    @NotBlank(message = "password must not be blank") String password) {}
