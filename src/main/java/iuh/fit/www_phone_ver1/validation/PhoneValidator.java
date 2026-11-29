package iuh.fit.www_phone_ver1.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/** Custom Bean Validation validator for Vietnamese 10-digit phone numbers. */
public class PhoneValidator implements ConstraintValidator<ValidPhone, String> {
  private static final Pattern VN_PHONE_PATTERN = Pattern.compile("^0[0-9]{9}$");

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    if (value == null || value.isBlank()) {
      return true;
    }
    return VN_PHONE_PATTERN.matcher(value.trim()).matches();
  }
}
