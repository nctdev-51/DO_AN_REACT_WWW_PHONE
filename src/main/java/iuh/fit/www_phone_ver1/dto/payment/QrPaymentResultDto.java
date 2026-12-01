package iuh.fit.www_phone_ver1.dto.payment;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Kết quả xác nhận thanh toán QR")
public record QrPaymentResultDto(
    boolean success,
    boolean expired,
    String message) {}
