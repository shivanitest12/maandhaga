package com.maandhaga.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Shop customers may choose any password; the only limit is the 72 UTF-8 bytes BCrypt can hash. Staff accounts
 * keep {@link StrongPassword}. Null is valid; combine with {@code @NotBlank} when required.
 */
@Documented
@Constraint(validatedBy = CustomerPasswordValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
public @interface CustomerPassword {

    String message() default "Password is too long (72 characters at most)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
