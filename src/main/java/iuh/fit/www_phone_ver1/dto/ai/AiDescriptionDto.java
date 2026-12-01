package iuh.fit.www_phone_ver1.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Mô tả và điểm nổi bật do AI tạo")
public record AiDescriptionDto(
    @Schema(description = "Nội dung mô tả") String description,
    @Schema(description = "Danh sách điểm nổi bật") List<String> keyFeatures) {}
