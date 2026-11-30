package iuh.fit.www_phone_ver1.dto.tracking;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;

@Schema(description = "Sự kiện tracking hành vi người dùng")
public record TrackEventRequest(
    @NotBlank @Schema(description = "Loại sự kiện", example = "VIEW_PRODUCT") String eventType,
    Long productId,
    String keyword,
    String pageUrl,
    Map<String, Object> meta) {}
