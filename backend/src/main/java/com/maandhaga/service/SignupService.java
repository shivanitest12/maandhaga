package com.maandhaga.service;

import com.maandhaga.dto.request.SignupOtpRequest;
import com.maandhaga.dto.response.SignupTokenResponse;

/**
 * Customer sign-up with e-mail verification: request a code, verify it, then choose a password. Only the last step
 * creates the account, so an address nobody can read mail for never becomes a customer.
 */
public interface SignupService {

    /** Mails a 6-digit code. 409 {@code EMAIL_ALREADY_REGISTERED} if the address has an account, 429 when throttled. */
    void requestOtp(SignupOtpRequest request, ClientInfo client);

    /** Checks the code (limited attempts) and returns a single-use token for {@link #complete}. */
    SignupTokenResponse verifyOtp(String email, String otp);

    /** Creates the CUSTOMER with the verified e-mail and the chosen password, then signs in. */
    AuthResult complete(String signupToken, String password, ClientInfo client);
}
