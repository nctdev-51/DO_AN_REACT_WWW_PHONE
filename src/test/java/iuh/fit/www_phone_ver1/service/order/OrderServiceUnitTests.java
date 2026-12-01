package iuh.fit.www_phone_ver1.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import iuh.fit.www_phone_ver1.dto.cart.Cart;
import iuh.fit.www_phone_ver1.dto.order.CheckoutForm;
import iuh.fit.www_phone_ver1.entity.Order;
import iuh.fit.www_phone_ver1.entity.OrderDetail;
import iuh.fit.www_phone_ver1.entity.Product;
import iuh.fit.www_phone_ver1.entity.ProductVariant;
import iuh.fit.www_phone_ver1.entity.User;
import iuh.fit.www_phone_ver1.repository.OrderDetailRepository;
import iuh.fit.www_phone_ver1.repository.OrderRepository;
import iuh.fit.www_phone_ver1.repository.ProductVariantRepository;
import iuh.fit.www_phone_ver1.repository.UserRepository;
import iuh.fit.www_phone_ver1.service.catalog.StoreExperienceService;
import iuh.fit.www_phone_ver1.service.mail.MailService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unused", "SpellCheckingInspection"})
class OrderServiceUnitTests {

  @Mock private OrderRepository orders;
  @Mock private ProductVariantRepository variants;
  @Mock private UserRepository users;
  @Mock private MailService mail;
  @Mock private PricingService pricing;
  @Mock private OrderHistoryService history;
  @Mock private LoyaltyService loyalty;
  @Mock private AddressDirectory directory;
  @Mock private StoreExperienceService experience;
  @Mock private OrderDetailRepository orderDetails;
  @Mock private org.springframework.core.env.Environment environment;

  @InjectMocks private OrderService orderService;

  private Product createSampleProduct(Long id, String name, int status) {
    Product product = new Product();
    product.setId(id);
    product.setName(name);
    product.setStatus(status);
    return product;
  }

  private ProductVariant createSampleVariant(Long id, Product product, int stock, BigDecimal price) {
    ProductVariant variant = new ProductVariant();
    variant.setId(id);
    variant.setProduct(product);
    variant.setActive(true);
    variant.setColor("Titan");
    variant.setStorage("128GB");
    variant.setStock(stock);
    variant.setPrice(price);
    return variant;
  }

  @Nested
  @DisplayName("placeOrder Validation & Edge Cases")
  class PlaceOrderValidationTests {

    @Test
    @DisplayName("placeOrder: throws IllegalArgumentException when cart is null or empty")
    void placeOrder_emptyCart_throws() {
      CheckoutForm form = new CheckoutForm();

      assertThatThrownBy(() -> orderService.placeOrder(null, "user@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Giỏ hàng trống.");

      Cart emptyCart = new Cart();
      assertThatThrownBy(() -> orderService.placeOrder(emptyCart, "user@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Giỏ hàng trống.");
    }

    @Test
    @DisplayName("placeOrder: throws when user is not found")
    void placeOrder_userNotFound_throws() {
      Product product = createSampleProduct(1L, "iPhone 15", 1);
      ProductVariant variant = createSampleVariant(10L, product, 5, BigDecimal.valueOf(20_000_000));

      Cart cart = new Cart();
      cart.addItem(variant, 1);

      when(users.findByEmail("unknown@ptv.vn")).thenReturn(Optional.empty());

      CheckoutForm form = new CheckoutForm();
      assertThatThrownBy(() -> orderService.placeOrder(cart, "unknown@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Không tìm thấy tài khoản.");
    }

    @Test
    @DisplayName("placeOrder: throws when user account is locked (status != 1)")
    void placeOrder_lockedUser_throws() {
      Product product = createSampleProduct(1L, "iPhone 15", 1);
      ProductVariant variant = createSampleVariant(10L, product, 5, BigDecimal.valueOf(20_000_000));

      Cart cart = new Cart();
      cart.addItem(variant, 1);

      User lockedUser = new User();
      lockedUser.setEmail("locked@ptv.vn");
      lockedUser.setStatus(0);
      when(users.findByEmail("locked@ptv.vn")).thenReturn(Optional.of(lockedUser));

      CheckoutForm form = new CheckoutForm();
      assertThatThrownBy(() -> orderService.placeOrder(cart, "locked@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Tài khoản đã bị khóa.");
    }

    @Test
    @DisplayName("placeOrder: throws when variant or parent product is inactive")
    void placeOrder_inactiveProductOrVariant_throws() {
      Product product = createSampleProduct(1L, "iPhone 15", 1);
      ProductVariant variant = createSampleVariant(10L, product, 5, BigDecimal.valueOf(20_000_000));

      Cart cart = new Cart();
      cart.addItem(variant, 1);

      User user = new User();
      user.setEmail("user@ptv.vn");
      user.setStatus(1);
      when(users.findByEmail("user@ptv.vn")).thenReturn(Optional.of(user));

      // Inactive product
      Product inactiveProduct = createSampleProduct(1L, "iPhone 15", 0);
      ProductVariant lockedVariant = createSampleVariant(10L, inactiveProduct, 5, BigDecimal.valueOf(20_000_000));
      when(variants.lockAll(List.of(10L))).thenReturn(List.of(lockedVariant));

      CheckoutForm form = new CheckoutForm();
      assertThatThrownBy(() -> orderService.placeOrder(cart, "user@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("đã ngừng kinh doanh");
    }

    @Test
    @DisplayName("placeOrder: throws when requested quantity exceeds available stock")
    void placeOrder_insufficientStock_throws() {
      Product product = createSampleProduct(1L, "iPhone 15", 1);
      ProductVariant variant = createSampleVariant(10L, product, 10, BigDecimal.valueOf(20_000_000));

      Cart cart = new Cart();
      cart.addItem(variant, 5);

      User user = new User();
      user.setEmail("user@ptv.vn");
      user.setStatus(1);
      when(users.findByEmail("user@ptv.vn")).thenReturn(Optional.of(user));

      // Variant stock decreased to 2
      ProductVariant lockedVariant = createSampleVariant(10L, product, 2, BigDecimal.valueOf(20_000_000));
      when(variants.lockAll(List.of(10L))).thenReturn(List.of(lockedVariant));

      CheckoutForm form = new CheckoutForm();
      assertThatThrownBy(() -> orderService.placeOrder(cart, "user@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Chỉ còn 2 sản phẩm");
    }
  }

  @Nested
  @DisplayName("Order Actions: Cancel, Retry VNPay, Switch COD")
  class OrderActionTests {

    @Test
    @DisplayName("cancelByCustomer: throws when order user email does not match")
    void cancelByCustomer_wrongUser_throws() {
      Order order = new Order();
      order.setId(100L);
      User user = new User();
      user.setEmail("owner@ptv.vn");
      order.setUser(user);

      when(orders.findForUpdate(100L)).thenReturn(Optional.of(order));

      assertThatThrownBy(() -> orderService.cancelByCustomer(100L, "hacker@ptv.vn", "Reason"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Không tìm thấy đơn hàng.");
    }

    @Test
    @DisplayName("cancelByCustomer: throws when order is not PENDING")
    void cancelByCustomer_notPending_throws() {
      Order order = new Order();
      order.setId(100L);
      order.setStatus(OrderStatuses.SHIPPING);
      User user = new User();
      user.setEmail("owner@ptv.vn");
      order.setUser(user);

      when(orders.findForUpdate(100L)).thenReturn(Optional.of(order));

      assertThatThrownBy(() -> orderService.cancelByCustomer(100L, "owner@ptv.vn", "Reason"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Chỉ có thể hủy đơn đang chờ xử lý.");
    }

    @Test
    @DisplayName("cancelByCustomer: throws when online payment is already paid")
    void cancelByCustomer_alreadyPaid_throws() {
      Order order = new Order();
      order.setId(100L);
      order.setStatus(OrderStatuses.PENDING);
      order.setPaymentStatus("PAID");
      User user = new User();
      user.setEmail("owner@ptv.vn");
      order.setUser(user);

      when(orders.findForUpdate(100L)).thenReturn(Optional.of(order));

      assertThatThrownBy(() -> orderService.cancelByCustomer(100L, "owner@ptv.vn", "Reason"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Đơn đã thanh toán online");
    }

    @Test
    @DisplayName("cancelByCustomer: restores stock and cancels pending unpaid order")
    void cancelByCustomer_restoresStockAndCancels() {
      Order order = new Order();
      order.setId(100L);
      order.setStatus(OrderStatuses.PENDING);
      order.setPaymentStatus("UNPAID");
      User user = new User();
      user.setEmail("owner@ptv.vn");
      order.setUser(user);

      ProductVariant variant = new ProductVariant();
      variant.setId(20L);
      variant.setStock(5);

      OrderDetail detail = new OrderDetail();
      detail.setVariant(variant);
      detail.setQuantity(2);
      order.setOrderDetails(List.of(detail));

      when(orders.findForUpdate(100L)).thenReturn(Optional.of(order));
      when(variants.lockAll(List.of(20L))).thenReturn(List.of(variant));

      orderService.cancelByCustomer(100L, "owner@ptv.vn", "Đổi ý không mua nữa");

      assertThat(order.getStatus()).isEqualTo(OrderStatuses.CANCELLED);
      assertThat(order.getCancellationReason()).isEqualTo("Đổi ý không mua nữa");
      assertThat(variant.getStock()).isEqualTo(7); // 5 + 2 restored
      verify(loyalty).cancelled(order);
    }

    @Test
    @DisplayName("switchToCod: converts VNPay unpaid order to COD")
    void switchToCod_success() {
      Order order = new Order();
      order.setId(100L);
      order.setStatus(OrderStatuses.PENDING);
      order.setPaymentMethod("VNPAY");
      order.setPaymentStatus("UNPAID");
      order.setOrderDate(LocalDateTime.now());
      User user = new User();
      user.setEmail("owner@ptv.vn");
      order.setUser(user);

      when(orders.findForUpdate(100L)).thenReturn(Optional.of(order));
      when(orders.saveAndFlush(order)).thenReturn(order);

      Order result = orderService.switchToCod(100L, "owner@ptv.vn");

      assertThat(result.getPaymentMethod()).isEqualTo("COD");
      assertThat(result.getPaymentStatus()).isEqualTo("UNPAID");
      assertThat(result.getPaymentExpiresAt()).isNull();
      verify(history).append(any(Order.class), eq("Khách hàng"), any());
    }
  }
}
