package com.maandhaga.dto.request;

import com.maandhaga.validation.CustomerPassword;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank @Size(max = 128) String currentPassword,
        @NotBlank @CustomerPassword String newPassword) {
}
