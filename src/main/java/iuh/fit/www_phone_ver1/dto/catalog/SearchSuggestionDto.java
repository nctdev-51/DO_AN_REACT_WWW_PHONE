package iuh.fit.www_phone_ver1.dto.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Gợi ý tìm kiếm sản phẩm")
public record SearchSuggestionDto(
    Long id,
    String name,
    String image,
    BigDecimal price) {}
