package iuh.fit.www_phone_ver1.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Validates that a Vietnamese phone number consists of 10 digits starting with 0. */
@Documented
@Constraint(validatedBy = PhoneValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPhone {
  String message() default "Số điện thoại gồm 10 chữ số, bắt đầu bằng 0";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
