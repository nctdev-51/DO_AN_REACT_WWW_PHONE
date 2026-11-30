package iuh.fit.www_phone_ver1.dto.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Thông tin CSRF token")
public record CsrfTokenDto(
    @Schema(description = "Tên tham số") String parameterName,
    @Schema(description = "Tên HTTP header") String headerName,
    @Schema(description = "Giá trị token") String token) {}
