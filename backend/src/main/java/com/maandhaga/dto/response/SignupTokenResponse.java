package com.maandhaga.dto.response;

/** Returned when the e-mail code is correct: a single-use token that lets the customer choose a password. */
public record SignupTokenResponse(String signupToken, long expiresIn) {
}
