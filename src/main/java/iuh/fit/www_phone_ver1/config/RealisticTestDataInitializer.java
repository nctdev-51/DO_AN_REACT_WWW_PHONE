package iuh.fit.www_phone_ver1.config;

import iuh.fit.www_phone_ver1.entity.*;
import iuh.fit.www_phone_ver1.repository.*;
import iuh.fit.www_phone_ver1.service.order.OrderStatuses;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds diverse, realistic Vietnamese retail data (customers, addresses, multi-status orders,
 * loyalty ledger entries, reviews, support requests, consultations, refunds, and banners) when
 * {@code app.realistic-data.enabled=true}.
 */
@Component
@ConditionalOnProperty(name = "app.realistic-data.enabled", havingValue = "true")
@org.springframework.core.annotation.Order(50)
public class RealisticTestDataInitializer implements CommandLineRunner {

  private final UserRepository users;
  private final RoleRepository roles;
  private final AddressRepository addresses;
  private final ProductRepository products;
  private final OrderRepository orders;
  private final LoyaltyRepository loyalty;
  private final ReviewRepository reviews;
  private final WishlistRepository wishlist;
  private final SupportRequestRepository support;
  private final ConsultationRepository consultations;
  private final RefundRepository refunds;
  private final CampaignBannerRepository banners;
  private final PasswordEncoder passwordEncoder;

  public RealisticTestDataInitializer(
      UserRepository users,
      RoleRepository roles,
      AddressRepository addresses,
      ProductRepository products,
      OrderRepository orders,
      LoyaltyRepository loyalty,
      ReviewRepository reviews,
      WishlistRepository wishlist,
      SupportRequestRepository support,
      ConsultationRepository consultations,
      RefundRepository refunds,
      CampaignBannerRepository banners,
      PasswordEncoder passwordEncoder) {
    this.users = users;
    this.roles = roles;
    this.addresses = addresses;
    this.products = products;
    this.orders = orders;
    this.loyalty = loyalty;
    this.reviews = reviews;
    this.wishlist = wishlist;
    this.support = support;
    this.consultations = consultations;
    this.refunds = refunds;
    this.banners = banners;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  @Transactional
  public void run(String... args) {
    if (users.findByEmail("minh.anh@ptvmobile.vn").isPresent()) {
      return;
    }

    Role userRole =
        roles
            .findByName("USER")
            .orElseGet(() -> roles.save(Role.builder().name("USER").build()));

    String encoded = passwordEncoder.encode("Customer123!");
    User minhAnh =
        createCustomer(
            "Nguyễn Minh Anh",
            "minh.anh@ptvmobile.vn",
            "0901234561",
            "120 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh",
            encoded,
            userRole);
    User hoangNam =
        createCustomer(
            "Trần Hoàng Nam",
            "hoang.nam@ptvmobile.vn",
            "0912345672",
            "45 Xuân Thủy, Phường Dịch Vọng Hậu, Cầu Giấy, Hà Nội",
            encoded,
            userRole);
    User thaoVy =
        createCustomer(
            "Lê Thảo Vy",
            "thao.vy@ptvmobile.vn",
            "0934567893",
            "88 Bạch Đằng, Phường Hải Châu I, Hải Châu, Đà Nẵng",
            encoded,
            userRole);
    User quocBao =
        createCustomer(
            "Phạm Quốc Bảo",
            "quoc.bao@ptvmobile.vn",
            "0978123454",
            "15 Hòa Bình, Phường Tân An, Ninh Kiều, Cần Thơ",
            encoded,
            userRole);

    seedAddress(
        minhAnh, "Nguyễn Minh Anh", "0901234561", "120 Nguyễn Huệ", "TP. Hồ Chí Minh", "Bến Nghé", true);
    seedAddress(
        hoangNam, "Trần Hoàng Nam", "0912345672", "45 Xuân Thủy", "Hà Nội", "Dịch Vọng Hậu", true);
    seedAddress(thaoVy, "Lê Thảo Vy", "0934567893", "88 Bạch Đằng", "Đà Nẵng", "Hải Châu I", true);
    seedAddress(quocBao, "Phạm Quốc Bảo", "0978123454", "15 Hòa Bình", "Cần Thơ", "Tân An", true);

    List<Product> catalog = products.findByStatus(1);
    if (catalog.isEmpty()) {
      return;
    }

    Product p1 = findBySkuOrFallback(catalog, "PS-IPHONE-16-PRO-MAX", 0);
    Product p2 = findBySkuOrFallback(catalog, "PS-SAMSUNG-GALAXY-S25", 1);
    Product p3 = findBySkuOrFallback(catalog, "PS-XIAOMI-15", 2);
    Product p4 = findBySkuOrFallback(catalog, "PS-OPPO-RENO13", 3);
    Product p5 = findBySkuOrFallback(catalog, "PS-IPHONE-16", 4);

    LocalDateTime now = LocalDateTime.now();

    // 1. Đơn đã giao trải đều 6 tháng gần nhất để biểu đồ Dashboard có đủ 6 cột doanh thu
    List<Product> pool = List.of(p1, p2, p3, p4, p5);
    List<User> buyerPool = List.of(minhAnh, hoangNam, thaoVy, quocBao);
    Order deliveredVnpay = null;
    Order deliveredForPartialRefund = null;
    for (int monthsAgo = 5; monthsAgo >= 0; monthsAgo--) {
      int ordersInMonth = (monthsAgo % 2 == 0) ? 3 : 2;
      for (int idx = 0; idx < ordersInMonth; idx++) {
        LocalDateTime orderTime =
            monthsAgo == 0 ? now.minusDays(5 - idx) : now.minusMonths(monthsAgo).withDayOfMonth(10 + idx * 5);
        LocalDateTime deliveredTime =
            monthsAgo == 0 ? now.minusDays(2 - Math.min(idx, 1)) : orderTime.plusDays(3);
        User buyer = buyerPool.get((monthsAgo + idx) % buyerPool.size());
        Product prod = pool.get((monthsAgo + idx) % pool.size());
        String method = (idx % 3 == 0) ? "VNPAY" : (idx % 3 == 1 ? "COD" : "QR");
        String code = (idx == 0) ? "PTV200" : null;
        BigDecimal disc = (idx == 0) ? BigDecimal.valueOf(200000) : BigDecimal.ZERO;
        Order saved =
            orders.save(
                buildOrder(
                    buyer,
                    OrderStatuses.DELIVERED,
                    method,
                    "PAID",
                    prod,
                    orderTime,
                    deliveredTime,
                    "GHN-DEMO-" + (8800 + monthsAgo * 10 + idx),
                    code,
                    disc));
        if (monthsAgo == 0 && idx == 0) {
          deliveredVnpay = saved;
          saved.setPointsEarned(180);
          deliveredVnpay = orders.save(saved);
          LoyaltyEntry earnEntry = new LoyaltyEntry();
          earnEntry.setUser(buyer);
          earnEntry.setOrder(deliveredVnpay);
          earnEntry.setReference("SEED-EARN-" + deliveredVnpay.getId());
          earnEntry.setPoints(180);
          earnEntry.setDescription("Tích điểm từ đơn hàng #" + deliveredVnpay.getId());
          earnEntry.setCreatedAt(deliveredTime);
          loyalty.save(earnEntry);
        }
        if (monthsAgo == 1 && idx == 0) {
          deliveredForPartialRefund = saved;
        }
      }
    }

    // 1b. Khoản hoàn tiền COMPLETED cho 1 đơn đã giao (để Dashboard hiện số liệu Đã hoàn & Doanh thu thuần)
    if (deliveredForPartialRefund != null) {
      Refund completedRefund = new Refund();
      completedRefund.setOrder(deliveredForPartialRefund);
      completedRefund.setAmount(BigDecimal.valueOf(1500000));
      completedRefund.setStatus("COMPLETED");
      completedRefund.setReason("Hoàn tiền chênh lệch phụ kiện kèm theo chương trình ưu đãi");
      completedRefund.setSettlementReference("VNP-REF-2026-01");
      completedRefund.setCreatedAt(now.minusDays(20));
      completedRefund.setCompletedAt(now.minusDays(18));
      refunds.save(completedRefund);
    }

    // 2. Đơn đã giao gần đây của Thảo Vy (COD) để test viết review, yêu cầu bảo hành/đổi trả
    Order deliveredCod =
        orders.save(
            buildOrder(
                thaoVy,
                OrderStatuses.DELIVERED,
                "COD",
                "PAID",
                p2,
                now.minusDays(4),
                now.minusDays(1),
                "GHN-DEMO-8802",
                null,
                BigDecimal.ZERO));

    // 3. Đơn đang giao
    orders.save(
        buildOrder(
            hoangNam,
            OrderStatuses.SHIPPING,
            "COD",
            "UNPAID",
            p3,
            now.minusDays(2),
            null,
            "GHN-DEMO-8803",
            null,
            BigDecimal.ZERO));

    // 4. Đơn chờ xử lý COD
    orders.save(
        buildOrder(
            minhAnh,
            OrderStatuses.PENDING,
            "COD",
            "UNPAID",
            p4,
            now.minusHours(6),
            null,
            null,
            null,
            BigDecimal.ZERO));

    // 5. Đơn chờ thanh toán VNPay & QR (còn hạn để test thanh toán lại / chuyển COD)
    Order pendingVnpay =
        buildOrder(
            hoangNam,
            OrderStatuses.PENDING,
            "VNPAY",
            "UNPAID",
            p5,
            now.minusMinutes(2),
            null,
            null,
            null,
            BigDecimal.ZERO);
    pendingVnpay.setPaymentExpiresAt(now.plusMinutes(13));
    orders.save(pendingVnpay);

    Order pendingQr =
        buildOrder(
            quocBao,
            OrderStatuses.PENDING,
            "QR",
            "UNPAID",
            p4,
            now.minusMinutes(1),
            null,
            null,
            null,
            BigDecimal.ZERO);
    pendingQr.setPaymentChannel("VIETQR");
    pendingQr.setPaymentExpiresAt(now.plusMinutes(4));
    pendingQr.setQrToken(UUID.randomUUID().toString().replace("-", ""));
    orders.save(pendingQr);

    // 6. Đơn đã hủy cần hoàn tiền (test luồng đối soát hoàn tiền Admin)
    Order cancelledRefund =
        buildOrder(
            thaoVy,
            OrderStatuses.CANCELLED,
            "VNPAY",
            "REFUND_REQUIRED",
            p3,
            now.minusDays(3),
            null,
            null,
            null,
            BigDecimal.ZERO);
    cancelledRefund.setCancellationReason("Khách đổi sang phiên bản dung lượng cao hơn");
    cancelledRefund = orders.save(cancelledRefund);
    Refund refund = new Refund();
    refund.setOrder(cancelledRefund);
    refund.setAmount(cancelledRefund.getTotalAmount());
    refund.setStatus("PENDING");
    refund.setReason("Hoàn tiền đơn VNPay đã hủy trước khi giao");
    refund.setCreatedAt(now.minusDays(2));
    refunds.save(refund);

    // 7. Đánh giá sản phẩm thực tế
    seedReview(
        minhAnh, p1, 5, "Máy cầm chắc tay, camera chụp đêm rất nét, giao hàng nhanh đúng hẹn.", now.minusDays(1));
    seedReview(
        hoangNam, p1, 5, "Màn hình 120Hz mượt, pin dùng cả ngày thoải mái.", now.minusDays(2));
    seedReview(
        thaoVy, p2, 5, "Thiết kế gọn đẹp, AI dịch thuật rất tiện khi đi công tác.", now.minusHours(20));
    seedReview(
        quocBao, p2, 4, "Hiệu năng mạnh, sạc nhanh ổn, hộp đóng gói cẩn thận.", now.minusDays(3));
    seedReview(
        minhAnh, p3, 4, "Camera Leica màu đẹp, chơi game nặng hơi ấm nhẹ nhưng chấp nhận được.", now.minusDays(4));
    seedReview(
        quocBao, p4, 3, "Thiết kế mỏng nhẹ, pin ổn trong tầm giá tầm trung.", now.minusDays(1));

    // 8. Wishlist
    seedWishlist(minhAnh, p2, now.minusDays(2));
    seedWishlist(hoangNam, p1, now.minusDays(1));
    seedWishlist(quocBao, p5, now.minusHours(12));

    // 9. Yêu cầu hỗ trợ bảo hành / đổi trả
    if (!deliveredVnpay.getOrderDetails().isEmpty()) {
      SupportRequest warrantyReq = new SupportRequest();
      warrantyReq.setOrderDetail(deliveredVnpay.getOrderDetails().get(0));
      warrantyReq.setType("WARRANTY");
      warrantyReq.setStatus("REQUESTED");
      warrantyReq.setQuantity(1);
      warrantyReq.setReason("Loa ngoài có tiếng rè nhẹ khi mở âm lượng tối đa, nhờ kỹ thuật kiểm tra.");
      warrantyReq.setCreatedAt(now.minusHours(10));
      warrantyReq.setUpdatedAt(now.minusHours(10));
      support.save(warrantyReq);
    }
    if (!deliveredCod.getOrderDetails().isEmpty()) {
      SupportRequest returnReq = new SupportRequest();
      returnReq.setOrderDetail(deliveredCod.getOrderDetails().get(0));
      returnReq.setType("RETURN");
      returnReq.setStatus("APPROVED");
      returnReq.setQuantity(1);
      returnReq.setReason("Muốn đổi sang màu khác còn nguyên seal hộp.");
      returnReq.setResponse("Đã duyệt yêu cầu, vui lòng gửi máy về chi nhánh gần nhất trong 3 ngày.");
      returnReq.setCreatedAt(now.minusDays(1));
      returnReq.setUpdatedAt(now.minusHours(5));
      support.save(returnReq);
    }

    // 10. Tư vấn trả góp & thu cũ đổi mới
    Consultation c1 = new Consultation();
    c1.setUser(hoangNam);
    c1.setProduct(p1);
    c1.setType("INSTALLMENT");
    c1.setStatus("QUOTED");
    c1.setContactName(hoangNam.getFullName());
    c1.setPhone(hoangNam.getPhone());
    c1.setMessage("Nhờ shop tư vấn trả góp 0% qua thẻ tín dụng kỳ hạn 12 tháng.");
    c1.setQuotedAmount(BigDecimal.valueOf(2850000));
    c1.setResponse("Trả trước 0đ, góp khoảng 2.850.000đ/tháng trong 12 tháng qua thẻ tín dụng.");
    c1.setCreatedAt(now.minusDays(2));
    c1.setUpdatedAt(now.minusDays(1));
    consultations.save(c1);

    Consultation c2 = new Consultation();
    c2.setUser(quocBao);
    c2.setProduct(p2);
    c2.setType("TRADE_IN");
    c2.setStatus("REQUESTED");
    c2.setContactName(quocBao.getFullName());
    c2.setPhone(quocBao.getPhone());
    c2.setMessage("Mình có iPhone 14 Pro 128GB ngoại hình đẹp 98% muốn thu cũ lên đời Galaxy S25.");
    c2.setCreatedAt(now.minusHours(8));
    consultations.save(c2);

    // 11. Banner chiến dịch nếu chưa có
    if (banners.count() == 0) {
      CampaignBanner hero = new CampaignBanner();
      hero.setTitle("Tuần lễ Flagship 2026");
      hero.setSubtitle("Giảm đến 200.000đ với mã PTV200, freeship toàn quốc từ 2 triệu.");
      hero.setActionLabel("Xem ưu đãi ngay");
      hero.setTarget("PRODUCT");
      hero.setProduct(p1);
      hero.setTheme("DARK");
      hero.setPlacement("HERO");
      hero.setPosition(1);
      hero.setActive(true);
      hero.setStartsAt(now.minusDays(1));
      hero.setEndsAt(now.plusDays(30));
      banners.save(hero);

      CampaignBanner tile = new CampaignBanner();
      tile.setTitle("Galaxy S25 Series – AI Thế Hệ Mới");
      tile.setSubtitle("Hỗ trợ thu cũ đổi mới & trả góp 0%.");
      tile.setActionLabel("Khám phá ngay");
      tile.setTarget("SEARCH");
      tile.setSearchKeyword("Samsung");
      tile.setTheme("LIGHT");
      tile.setPlacement("TILE");
      tile.setPosition(2);
      tile.setActive(true);
      tile.setStartsAt(now.minusDays(1));
      tile.setEndsAt(now.plusDays(30));
      banners.save(tile);
    }
  }

  private User createCustomer(
      String fullName, String email, String phone, String address, String encodedPass, Role role) {
    User user =
        User.builder()
            .fullName(fullName)
            .email(email)
            .phone(phone)
            .address(address)
            .password(encodedPass)
            .status(1)
            .emailVerified(true)
            .build();
    user.getRoles().add(role);
    return users.save(user);
  }

  private void seedAddress(
      User user,
      String recipient,
      String phone,
      String line,
      String province,
      String ward,
      boolean isDefault) {
    Address addr = new Address();
    addr.setUser(user);
    addr.setRecipientName(recipient);
    addr.setPhone(phone);
    addr.setLine(line);
    addr.setProvince(province);
    addr.setWard(ward);
    addr.setDefaultAddress(isDefault);
    addresses.save(addr);
  }

  private Product findBySkuOrFallback(List<Product> catalog, String sku, int fallbackIndex) {
    return products
        .findBySku(sku)
        .orElseGet(() -> catalog.get(Math.min(fallbackIndex, catalog.size() - 1)));
  }

  private Order buildOrder(
      User user,
      String status,
      String paymentMethod,
      String paymentStatus,
      Product product,
      LocalDateTime orderDate,
      LocalDateTime deliveredAt,
      String trackingCode,
      String promoCode,
      BigDecimal discount) {
    ProductVariant variant = product.getDefaultVariant();
    BigDecimal unitPrice = variant != null ? variant.getPrice() : product.getPrice();
    BigDecimal total = unitPrice.subtract(discount).max(BigDecimal.ZERO);

    Order order =
        Order.builder()
            .user(user)
            .recipientName(user.getFullName())
            .phone(user.getPhone())
            .shippingAddress(user.getAddress())
            .status(status)
            .paymentMethod(paymentMethod)
            .paymentStatus(paymentStatus)
            .paymentReference("SEED-" + UUID.randomUUID().toString().substring(0, 12))
            .orderDate(orderDate)
            .deliveredAt(deliveredAt)
            .carrier(trackingCode != null ? "Giao Hàng Nhanh" : null)
            .trackingCode(trackingCode)
            .estimatedDeliveryFrom(LocalDate.now().plusDays(2))
            .estimatedDeliveryTo(LocalDate.now().plusDays(4))
            .subtotal(unitPrice)
            .discountAmount(discount)
            .shippingFee(BigDecimal.ZERO)
            .promotionCode(promoCode)
            .totalAmount(total)
            .build();

    OrderDetail detail =
        OrderDetail.builder()
            .order(order)
            .product(product)
            .variant(variant)
            .productName(product.getName())
            .variantLabel(variant != null ? variant.getLabel() : "Tiêu chuẩn")
            .sku(variant != null ? variant.getSku() : product.getSku())
            .warrantyMonths(product.getWarrantyMonths())
            .quantity(1)
            .price(unitPrice)
            .build();
    order.getOrderDetails().add(detail);

    OrderEvent createdEvent = new OrderEvent();
    createdEvent.setOrder(order);
    createdEvent.setActor("SYSTEM");
    createdEvent.setOrderStatus(OrderStatuses.PENDING);
    createdEvent.setPaymentStatus("UNPAID");
    createdEvent.setNote("Khởi tạo đơn hàng thành công.");
    createdEvent.setCreatedAt(orderDate);
    order.getEvents().add(createdEvent);

    if (!OrderStatuses.PENDING.equals(status)) {
      OrderEvent updatedEvent = new OrderEvent();
      updatedEvent.setOrder(order);
      updatedEvent.setActor("ADMIN");
      updatedEvent.setOrderStatus(status);
      updatedEvent.setPaymentStatus(paymentStatus);
      updatedEvent.setNote("Cập nhật trạng thái đơn: " + status);
      updatedEvent.setCreatedAt(deliveredAt != null ? deliveredAt : orderDate.plusHours(4));
      order.getEvents().add(updatedEvent);
    }
    return order;
  }

  private void seedReview(
      User user, Product product, int rating, String content, LocalDateTime createdAt) {
    if (reviews.findByUser_EmailAndProduct_Id(user.getEmail(), product.getId()).isEmpty()) {
      Review review = new Review();
      review.setUser(user);
      review.setProduct(product);
      review.setRating(rating);
      review.setContent(content);
      review.setCreatedAt(createdAt);
      reviews.save(review);
    }
  }

  private void seedWishlist(User user, Product product, LocalDateTime createdAt) {
    if (!wishlist.existsByUser_IdAndProduct_Id(user.getId(), product.getId())) {
      WishlistEntry entry = new WishlistEntry();
      entry.setUser(user);
      entry.setProduct(product);
      entry.setCreatedAt(createdAt);
      wishlist.save(entry);
    }
  }
}
