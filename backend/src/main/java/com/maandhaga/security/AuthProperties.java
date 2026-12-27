package com.maandhaga.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

/** {@code maandhaga.auth.*}: cookie, reset-token and throttling settings. */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "maandhaga.auth")
public class AuthProperties {

    private String refreshCookieName = "md_refresh";
    /** Forces the Secure cookie flag; it is also enabled by the prod profile and by server.ssl.enabled. */
    private boolean cookieSecure;
    private long resetTokenMinutes = 30;
    private int loginMaxFailuresPerIpEmail = 5;
    private int loginMaxFailuresPerEmail = 20;
    private int loginMaxFailuresPerIp = 60;
    private long loginWindowMinutes = 15;
    private int forgotMaxPerIp = 10;
    private int forgotMaxPerEmail = 3;
    /**
     * Allows the old one-step {@code POST /auth/register} (no e-mail check). Off by default: customers sign up with
     * the e-mailed code ({@code /auth/signup/*}); tests that need a quick account turn it on.
     */
    private boolean directRegisterEnabled;
    private long signupOtpMinutes = 10;
    private int signupOtpMaxAttempts = 5;
    private long signupTokenMinutes = 30;
    private int signupOtpMaxPerEmail = 5;
    private int signupOtpMaxPerIp = 20;
    /** Minimum gap between two codes for the same e-mail; 0 disables it. */
    private long signupOtpResendSeconds = 30;
}
