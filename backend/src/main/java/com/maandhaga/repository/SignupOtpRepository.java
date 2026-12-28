package com.maandhaga.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maandhaga.entity.SignupOtp;

import jakarta.persistence.LockModeType;

public interface SignupOtpRepository extends JpaRepository<SignupOtp, Long> {

    /** The newest sign-up attempt of this e-mail that is still open, row-locked (attempt counting under concurrency). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SignupOtp> findFirstByEmailAndConsumedAtIsNullOrderByIdDesc(String email);

    /** Row-locked lookup used when completing a sign-up (single use even under concurrent requests). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SignupOtp> findForUpdateBySignupTokenHash(String signupTokenHash);

    /** Closes every open attempt of the e-mail (only the newest code is valid). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update SignupOtp o set o.consumedAt = :now where o.email = :email and o.consumedAt is null")
    int consumeAllForEmail(@Param("email") String email, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from SignupOtp o where o.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);
}
