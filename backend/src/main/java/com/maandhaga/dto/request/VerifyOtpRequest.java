package com.maandhaga.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Step 2 of sign-up: the 6-digit code from the e-mail")
public record VerifyOtpRequest(
        @NotBlank @Email @Size(max = 190) String email,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "must be the 6-digit code from the e-mail") String otp) {
}
