package iuh.fit.www_phone_ver1.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Phản hồi từ chatbot")
public class ChatResponseDTO {
    @Schema(description = "Nội dung phản hồi")
    private String reply;
    @Schema(description = "Danh sách ID sản phẩm được gợi ý")
    private List<Long> suggestedProducts;
    @Schema(description = "Thông tin thẻ sản phẩm gợi ý")
    private List<ProductCardDTO> productCards;

    public ChatResponseDTO(String reply, List<Long> suggestedProducts) {
        this.reply = reply;
        this.suggestedProducts = suggestedProducts;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Thông tin rút gọn của sản phẩm")
    public static class ProductCardDTO {
        @Schema(description = "ID sản phẩm")
        private Long id;
        @Schema(description = "Tên sản phẩm")
        private String name;
        @Schema(description = "Giá hiển thị")
        private String price;
        @Schema(description = "Thương hiệu")
        private String brand;
        @Schema(description = "URL hình ảnh")
        private String imageUrl;

        public ProductCardDTO(Long id, String name, String price, String brand) {
            this(id, name, price, brand, null);
        }
    }
}
