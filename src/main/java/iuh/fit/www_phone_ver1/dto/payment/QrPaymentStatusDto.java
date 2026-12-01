package iuh.fit.www_phone_ver1.dto.payment;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Trạng thái thanh toán QR")
public record QrPaymentStatusDto(
    String paymentStatus,
    String orderStatus,
    long remainingSeconds) {}
