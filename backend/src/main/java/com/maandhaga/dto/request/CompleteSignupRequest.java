package com.maandhaga.dto.request;

import com.maandhaga.validation.CustomerPassword;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Step 3 of sign-up: the token from the verified code, and the password the customer chose")
public record CompleteSignupRequest(
        @NotBlank @Size(max = 200) String signupToken,
        @NotBlank @CustomerPassword String password) {
}
