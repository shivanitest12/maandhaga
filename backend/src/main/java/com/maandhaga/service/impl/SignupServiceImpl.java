package com.maandhaga.service.impl;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maandhaga.dto.request.SignupOtpRequest;
import com.maandhaga.dto.response.SignupTokenResponse;
import com.maandhaga.entity.Role;
import com.maandhaga.entity.SignupOtp;
import com.maandhaga.entity.User;
import com.maandhaga.entity.enums.RoleName;
import com.maandhaga.entity.enums.UserStatus;
import com.maandhaga.exception.ApiException;
import com.maandhaga.exception.BadRequestException;
import com.maandhaga.exception.ConflictException;
import com.maandhaga.repository.RoleRepository;
import com.maandhaga.repository.SignupOtpRepository;
import com.maandhaga.repository.UserRepository;
import com.maandhaga.security.AuthProperties;
import com.maandhaga.security.SlidingWindowRateLimiter;
import com.maandhaga.security.TokenHasher;
import com.maandhaga.security.TooManyRequestsException;
import com.maandhaga.service.AuthResult;
import com.maandhaga.service.ClientInfo;
import com.maandhaga.service.MailService;
import com.maandhaga.service.SignupService;
import com.maandhaga.validation.IndianPhoneValidator;

@Service
public class SignupServiceImpl implements SignupService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String BAD_CODE = "That code is not correct, or it has expired. Request a new one.";
    private static final String BAD_SIGNUP = "Your e-mail verification has expired. Please start again.";

    private final SignupOtpRepository otps;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final SessionIssuer sessions;
    private final MailService mail;
    private final AuthProperties props;
    private final SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(Duration.ofHours(1));

    public SignupServiceImpl(SignupOtpRepository otps, UserRepository users, RoleRepository roles,
            PasswordEncoder passwordEncoder, SessionIssuer sessions, MailService mail, AuthProperties props) {
        this.otps = otps;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.mail = mail;
        this.props = props;
    }

    // ------------------------------------------------------------------ step 1: mail a code

    @Override
    @Transactional
    public void requestOtp(SignupOtpRequest request, ClientInfo client) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED",
                    "This email is already registered. Please sign in.");
        }
        requireFreePhone(IndianPhoneValidator.normalize(request.phone()));
        String ipKey = "otp-ip:" + client.ip();
        String emailKey = "otp-email:" + email;
        String coolKey = "otp-cool:" + email;
        if (props.getSignupOtpResendSeconds() > 0
                && limiter.isLimited(coolKey, 1, Duration.ofSeconds(props.getSignupOtpResendSeconds()))) {
            throw new TooManyRequestsException("Please wait a few seconds before requesting another code.");
        }
        Duration hour = Duration.ofHours(1);
        if (limiter.isLimited(emailKey, props.getSignupOtpMaxPerEmail(), hour)
                || limiter.isLimited(ipKey, props.getSignupOtpMaxPerIp(), hour)) {
            throw new TooManyRequestsException("Too many verification codes requested. Please try again later.");
        }
        limiter.record(ipKey);
        limiter.record(emailKey);
        limiter.record(coolKey);

        Instant now = Instant.now();
        String code = newCode();
        otps.consumeAllForEmail(email, now);
        SignupOtp row = new SignupOtp();
        row.setEmail(email);
        row.setName(request.name().trim());
        row.setPhone(IndianPhoneValidator.normalize(request.phone()));
        row.setCodeHash(codeHash(email, code));
        row.setExpiresAt(now.plus(Duration.ofMinutes(props.getSignupOtpMinutes())));
        otps.save(row);
        mail.sendSignupOtp(email, row.getName(), code, props.getSignupOtpMinutes());
    }

    // ------------------------------------------------------------------ step 2: check the code

    /** A wrong guess must be counted even though the request fails, so the failure does not roll the count back. */
    @Override
    @Transactional(noRollbackFor = ApiException.class)
    public SignupTokenResponse verifyOtp(String rawEmail, String otp) {
        String email = normalizeEmail(rawEmail);
        Instant now = Instant.now();
        SignupOtp row = otps.findFirstByEmailAndConsumedAtIsNullOrderByIdDesc(email)
                .orElseThrow(() -> new BadRequestException("INVALID_OTP", BAD_CODE));
        if (row.getExpiresAt().isBefore(now) || row.getAttempts() >= props.getSignupOtpMaxAttempts()) {
            row.setConsumedAt(now);
            otps.save(row);
            throw new BadRequestException("INVALID_OTP", BAD_CODE);
        }
        boolean match = MessageDigest.isEqual(
                row.getCodeHash().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                codeHash(email, otp).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (!match) {
            row.setAttempts(row.getAttempts() + 1);
            if (row.getAttempts() >= props.getSignupOtpMaxAttempts()) {
                row.setConsumedAt(now);   // out of tries: a new code is needed
            }
            otps.save(row);
            throw new BadRequestException("INVALID_OTP", BAD_CODE);
        }
        String rawToken = TokenHasher.newToken();
        Duration ttl = Duration.ofMinutes(props.getSignupTokenMinutes());
        row.setVerifiedAt(now);
        row.setSignupTokenHash(TokenHasher.sha256(rawToken));
        row.setSignupTokenExpiresAt(now.plus(ttl));
        otps.save(row);
        return new SignupTokenResponse(rawToken, ttl.toSeconds());
    }

    // ------------------------------------------------------------------ step 3: choose a password

    @Override
    @Transactional
    public AuthResult complete(String rawToken, String password, ClientInfo client) {
        Instant now = Instant.now();
        SignupOtp row = otps.findForUpdateBySignupTokenHash(TokenHasher.sha256(rawToken.trim()))
                .orElseThrow(() -> new BadRequestException("INVALID_SIGNUP_TOKEN", BAD_SIGNUP));
        if (row.getConsumedAt() != null || row.getVerifiedAt() == null
                || row.getSignupTokenExpiresAt() == null || row.getSignupTokenExpiresAt().isBefore(now)) {
            throw new BadRequestException("INVALID_SIGNUP_TOKEN", BAD_SIGNUP);
        }
        if (users.existsByEmailIgnoreCase(row.getEmail())) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "This email is already registered. Please sign in.");
        }
        requireFreePhone(row.getPhone());
        Role customer = roles.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Role CUSTOMER is missing (seed migration not applied)"));
        User user = new User();
        user.setName(row.getName());
        user.setEmail(row.getEmail());
        user.setPhone(row.getPhone());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);   // the customer just proved they can read mail sent to this address
        user.setRoles(new HashSet<>(Set.of(customer)));
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "An account with this e-mail already exists");
        }
        row.setConsumedAt(now);
        otps.save(row);
        mail.sendWelcome(user.getEmail(), user.getName());
        return sessions.start(user, client);
    }

    // ------------------------------------------------------------------ helpers

    /** One account per mobile number. The number is optional, so a blank one is not checked. */
    private void requireFreePhone(String phone) {
        if (phone != null && users.existsByPhone(phone)) {
            throw new ConflictException("PHONE_ALREADY_REGISTERED",
                    "This mobile number is already registered. Please sign in.");
        }
    }

    private static String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    /** Bound to the e-mail so the same code hashes differently for different customers. */
    static String codeHash(String email, String code) {
        return TokenHasher.sha256(email + ":" + code);
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
