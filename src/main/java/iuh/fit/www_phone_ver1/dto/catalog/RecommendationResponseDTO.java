package iuh.fit.www_phone_ver1.dto.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** JSON response wrapper for product similarity recommendations. */
@Schema(description = "Kết quả gợi ý sản phẩm")
public record RecommendationResponseDTO(
    Long productId, String source, List<RecommendedProductDTO> recommendations) {}
