package iuh.fit.www_phone_ver1.dto.location;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tỉnh hoặc thành phố")
public record LocationDto(
    @Schema(description = "Mã địa danh", example = "79") String code,
    @Schema(description = "Tên địa danh", example = "Thành phố Hồ Chí Minh") String name) {}
