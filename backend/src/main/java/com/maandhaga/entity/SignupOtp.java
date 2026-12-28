package com.maandhaga.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * One e-mail verification attempt of a customer sign-up. The 6-digit code and the follow-up signup token are only
 * ever stored as SHA-256 hashes. See {@code docs/api/auth.md} (sign-up with e-mail verification).
 */
@Getter
@Setter
@Entity
@Table(name = "signup_otps")
public class SignupOtp extends BaseEntity {

    @Column(name = "email", nullable = false, length = 190)
    private String email;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "signup_token_hash", length = 64, unique = true)
    private String signupTokenHash;

    @Column(name = "signup_token_expires_at")
    private Instant signupTokenExpiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;
}
