package iuh.fit.www_phone_ver1.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Tin nhắn gửi đến chatbot")
public record ChatRequestDto(
    @NotBlank(message = "Nội dung tin nhắn không được để trống.")
    @Size(max = 500, message = "Tin nhắn vượt quá giới hạn 500 ký tự.")
    @Schema(description = "Nội dung tin nhắn", example = "Tư vấn điện thoại dưới 10 triệu")
    String message) {}
