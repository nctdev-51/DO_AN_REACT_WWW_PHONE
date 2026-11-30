package iuh.fit.www_phone_ver1.dto.location;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Phường, xã hoặc đặc khu")
public record WardDto(
    @Schema(description = "Mã phường/xã") String code,
    @Schema(description = "Tên phường/xã") String name) {}
