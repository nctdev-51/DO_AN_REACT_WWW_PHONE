package iuh.fit.www_phone_ver1.dto.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import iuh.fit.www_phone_ver1.entity.Product;
import iuh.fit.www_phone_ver1.entity.ProductVariant;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CartBusinessRulesTests {

  @Test
  void br01RejectsInactiveVariantsAndQuantitiesOutsideAllowedStock() {
    Cart cart = new Cart();
    assertThrows(IllegalArgumentException.class, () -> cart.addItem(variant(false, 8), 1));

    ProductVariant active = variant(true, 8);
    assertThrows(IllegalArgumentException.class, () -> cart.addItem(active, 0));
    assertThrows(IllegalArgumentException.class, () -> cart.addItem(active, 9));
    assertThrows(IllegalArgumentException.class, () -> cart.addItem(active, 100));
  }

  @Test
  void br01CombinesRepeatedAddsWithoutExceedingCurrentStock() {
    Cart cart = new Cart();
    ProductVariant active = variant(true, 8);

    cart.addItem(active, 3);
    cart.addItem(active, 5);

    assertEquals(8, cart.getTotalQuantity());
    assertThrows(IllegalArgumentException.class, () -> cart.addItem(active, 1));
  }

  private static ProductVariant variant(boolean active, int stock) {
    Product product =
        Product.builder()
            .id(1L)
            .name("Phone test")
            .sku("PHONE-TEST")
            .price(BigDecimal.valueOf(1_000_000))
            .status(1)
            .build();
    ProductVariant variant = new ProductVariant();
    variant.setId(1L);
    variant.setProduct(product);
    variant.setSku("PHONE-TEST-BLACK-128");
    variant.setColor("Black");
    variant.setStorage("128GB");
    variant.setPrice(BigDecimal.valueOf(1_000_000));
    variant.setStock(stock);
    variant.setActive(active);
    return variant;
  }
}
