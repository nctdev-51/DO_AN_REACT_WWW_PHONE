package iuh.fit.www_phone_ver1.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Kết quả so sánh hai sản phẩm")
public record AiComparisonDto(
    @Schema(description = "Nội dung so sánh") String comparison) {}
