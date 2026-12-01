package iuh.fit.www_phone_ver1.dto.order;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Ước tính phí và thời gian giao hàng")
public record DeliveryEstimateDto(
    String provinceName,
    BigDecimal fee,
    BigDecimal freeThreshold,
    int minDays,
    int maxDays) {}
