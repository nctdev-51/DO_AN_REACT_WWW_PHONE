package iuh.fit.www_phone_ver1.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Thông tin lỗi của API")
public record ApiErrorDto(
    @Schema(description = "Thông báo lỗi", example = "Yêu cầu không hợp lệ.") String error) {}
