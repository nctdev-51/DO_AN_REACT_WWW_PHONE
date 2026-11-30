package iuh.fit.www_phone_ver1.controller.api;

import iuh.fit.www_phone_ver1.dto.api.CsrfTokenDto;
import iuh.fit.www_phone_ver1.dto.common.ApiErrorDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provides a fresh CSRF token for the offline replay engine before re-submitting queued requests.
 */
@RestController
@RequestMapping("/api/csrf")
@Tag(name = "CSRF", description = "Cung cấp CSRF token cho các request nội bộ")
public class CsrfController {

  @GetMapping
  @Operation(summary = "Lấy CSRF token")
  public ResponseEntity<?> csrf(CsrfToken token, Principal principal) {
    if (principal == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(new ApiErrorDto("UNAUTHORIZED"));
    }
    return ResponseEntity.ok(
        new CsrfTokenDto(
            token.getParameterName(), token.getHeaderName(), token.getToken()));
  }
}
