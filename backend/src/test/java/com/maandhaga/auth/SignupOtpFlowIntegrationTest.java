package com.maandhaga.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maandhaga.entity.SignupOtp;
import com.maandhaga.entity.User;
import com.maandhaga.repository.SignupOtpRepository;
import com.maandhaga.repository.UserRepository;
import com.maandhaga.security.TokenHasher;
import com.maandhaga.support.AbstractIntegrationTest;

/** Sign-up with an e-mailed code: request, verify, choose a password, then sign in with it. */
class SignupOtpFlowIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "Sup3rSecret";
    private static final String CODE = "123456";
    private static final AtomicInteger IP = new AtomicInteger(1);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SignupOtpRepository otps;
    @Autowired UserRepository users;

    private static String uniqueEmail() {
        return "otp-" + UUID.randomUUID().toString().substring(0, 12) + "@maandhaga.test";
    }

    /** Every test uses its own client address, so the per-IP limit of one test never hits another. */
    private static RequestPostProcessor fromIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private MvcResult postJson(String ip, String path, Object body) throws Exception {
        return mvc.perform(post("/api/v1/auth" + path).with(fromIp(ip)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andReturn();
    }

    private JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }

    private String errorCode(MvcResult r) throws Exception {
        return body(r).path("error").path("code").asText();
    }

    private static String newIp() {
        return "10.77.0." + IP.getAndIncrement();
    }

    /** Each test customer needs a number of their own: one account per mobile number. */
    private static String phoneFor(String email) {
        return "8" + String.format("%09d", Math.floorMod(email.hashCode(), 1_000_000_000));
    }

    private MvcResult requestOtp(String ip, String email) throws Exception {
        return postJson(ip, "/signup/request-otp", Map.of("name", "Asha Verma", "email", email, "phone", phoneFor(email)));
    }

    /** The code only exists in the mail (disabled in tests), so the test replaces its hash with a known code. */
    private SignupOtp useKnownCode(String email) {
        // not the repository's row-locked finder: the test runs outside a transaction
        SignupOtp row = otps.findAll().stream()
                .filter(o -> o.getEmail().equals(email) && o.getConsumedAt() == null)
                .max(java.util.Comparator.comparing(SignupOtp::getId)).orElseThrow();
        row.setCodeHash(TokenHasher.sha256(email + ":" + CODE));
        return otps.saveAndFlush(row);
    }

    private MvcResult verify(String ip, String email, String code) throws Exception {
        return postJson(ip, "/signup/verify-otp", Map.of("email", email, "otp", code));
    }

    @Test
    void requestVerifyChoosePasswordThenSignIn() throws Exception {
        String ip = newIp();
        String email = uniqueEmail();

        assertThat(requestOtp(ip, email).getResponse().getStatus()).isEqualTo(200);
        assertThat(users.existsByEmailIgnoreCase(email)).as("no account before the password is chosen").isFalse();
        SignupOtp row = useKnownCode(email);
        assertThat(row.getCodeHash()).doesNotContain(CODE);   // only a hash is stored

        MvcResult verified = verify(ip, email, CODE);
        assertThat(verified.getResponse().getStatus()).isEqualTo(200);
        String token = body(verified).path("data").path("signupToken").asText();
        assertThat(token).isNotBlank();
        assertThat(users.existsByEmailIgnoreCase(email)).isFalse();

        MvcResult done = postJson(ip, "/signup/complete", Map.of("signupToken", token, "password", PASSWORD));
        assertThat(done.getResponse().getStatus()).isEqualTo(201);
        JsonNode user = body(done).path("data").path("user");
        assertThat(user.path("email").asText()).isEqualTo(email);
        assertThat(user.path("name").asText()).isEqualTo("Asha Verma");
        assertThat(user.path("phone").asText()).isEqualTo(phoneFor(email));
        assertThat(user.path("emailVerified").asBoolean()).isTrue();
        assertThat(done.getResponse().getCookie("md_refresh")).isNotNull();
        assertThat(body(done).path("data").path("accessToken").asText()).isNotBlank();
        User saved = users.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(saved.isEmailVerified()).isTrue();

        // the chosen password signs in, and the token is single use
        MvcResult login = postJson(ip, "/login", Map.of("email", email, "password", PASSWORD));
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        MvcResult again = postJson(ip, "/signup/complete", Map.of("signupToken", token, "password", PASSWORD));
        assertThat(again.getResponse().getStatus()).isEqualTo(400);
        assertThat(errorCode(again)).isEqualTo("INVALID_SIGNUP_TOKEN");
    }

    @Test
    void anAddressWithAnAccountCannotStartASignup() throws Exception {
        String ip = newIp();
        String email = uniqueEmail();
        requestOtp(ip, email);
        String token = body(verifyWithKnownCode(ip, email)).path("data").path("signupToken").asText();
        postJson(ip, "/signup/complete", Map.of("signupToken", token, "password", PASSWORD));

        MvcResult second = requestOtp(newIp(), email);
        assertThat(second.getResponse().getStatus()).isEqualTo(409);
        assertThat(errorCode(second)).isEqualTo("EMAIL_ALREADY_REGISTERED");
    }

    private MvcResult verifyWithKnownCode(String ip, String email) throws Exception {
        useKnownCode(email);
        return verify(ip, email, CODE);
    }

    @Test
    void aWrongCodeIsRefusedAndTheFifthWrongGuessKillsTheCode() throws Exception {
        String ip = newIp();
        String email = uniqueEmail();
        requestOtp(ip, email);
        useKnownCode(email);

        for (int i = 0; i < 5; i++) {
            MvcResult wrong = verify(ip, email, "000000");
            assertThat(wrong.getResponse().getStatus()).isEqualTo(400);
            assertThat(errorCode(wrong)).isEqualTo("INVALID_OTP");
        }
        // even the right code is refused now: the attempts were counted and a new code is needed
        MvcResult late = verify(ip, email, CODE);
        assertThat(late.getResponse().getStatus()).isEqualTo(400);
        assertThat(errorCode(late)).isEqualTo("INVALID_OTP");
    }

    @Test
    void anExpiredCodeIsRefused() throws Exception {
        String ip = newIp();
        String email = uniqueEmail();
        requestOtp(ip, email);
        SignupOtp row = useKnownCode(email);
        row.setExpiresAt(Instant.now().minus(Duration.ofMinutes(1)));
        otps.saveAndFlush(row);

        MvcResult res = verify(ip, email, CODE);
        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(errorCode(res)).isEqualTo("INVALID_OTP");
    }

    @Test
    void askingForAnotherCodeStraightAwayIsThrottled() throws Exception {
        String ip = newIp();
        String email = uniqueEmail();
        assertThat(requestOtp(ip, email).getResponse().getStatus()).isEqualTo(200);
        MvcResult again = requestOtp(ip, email);
        assertThat(again.getResponse().getStatus()).isEqualTo(429);
        assertThat(errorCode(again)).isEqualTo("TOO_MANY_ATTEMPTS");
    }

    @Test
    void tooLongPasswordKeepsTheTokenUsable() throws Exception {
        String ip = newIp();
        String email = uniqueEmail();
        requestOtp(ip, email);
        String token = body(verifyWithKnownCode(ip, email)).path("data").path("signupToken").asText();

        MvcResult weak = postJson(ip, "/signup/complete", Map.of("signupToken", token, "password", "a".repeat(73)));
        assertThat(weak.getResponse().getStatus()).isEqualTo(400);
        assertThat(errorCode(weak)).isEqualTo("VALIDATION_FAILED");

        MvcResult ok = postJson(ip, "/signup/complete", Map.of("signupToken", token, "password", "abc"));
        assertThat(ok.getResponse().getStatus()).as("any simple password is allowed").isEqualTo(201);
    }

    @Test
    void aMadeUpTokenOrCodeFormatIsRefused() throws Exception {
        String ip = newIp();
        MvcResult fake = postJson(ip, "/signup/complete", Map.of("signupToken", "nope", "password", PASSWORD));
        assertThat(fake.getResponse().getStatus()).isEqualTo(400);
        assertThat(errorCode(fake)).isEqualTo("INVALID_SIGNUP_TOKEN");

        MvcResult malformed = verify(ip, uniqueEmail(), "12ab");
        assertThat(malformed.getResponse().getStatus()).isEqualTo(400);
        assertThat(errorCode(malformed)).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void aMobileNumberCanOnlyBeUsedOnce() throws Exception {
        String ip = newIp();
        String phone = "9" + String.format("%09d", java.util.concurrent.ThreadLocalRandom.current().nextInt(1_000_000_000));
        String email = uniqueEmail();
        assertThat(postJson(ip, "/signup/request-otp", Map.of("name", "First", "email", email, "phone", phone))
                .getResponse().getStatus()).isEqualTo(200);
        String token = body(verifyWithKnownCode(ip, email)).path("data").path("signupToken").asText();
        assertThat(postJson(ip, "/signup/complete", Map.of("signupToken", token, "password", PASSWORD))
                .getResponse().getStatus()).isEqualTo(201);

        MvcResult again = postJson(ip, "/signup/request-otp",
                Map.of("name", "Second", "email", uniqueEmail(), "phone", "+91 " + phone));
        assertThat(again.getResponse().getStatus()).isEqualTo(409);
        assertThat(errorCode(again)).isEqualTo("PHONE_ALREADY_REGISTERED");
    }
}
