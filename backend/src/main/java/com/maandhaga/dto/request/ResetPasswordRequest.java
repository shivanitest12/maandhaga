package com.maandhaga.dto.request;

import com.maandhaga.validation.CustomerPassword;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank @Size(max = 200) String token,
        @NotBlank @CustomerPassword String newPassword) {
}
