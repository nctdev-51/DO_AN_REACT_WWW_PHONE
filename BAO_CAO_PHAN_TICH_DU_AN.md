# BÁO CÁO PHÂN TÍCH DỰ ÁN: HỆ THỐNG BÁN LẺ ĐIỆN THOẠI & PHỤ KIỆN PTV MOBILE (`WWW_PHONE_VER1`)

## 1. Tổng quan & Kiến trúc hệ thống

**PTV Mobile (`WWW_PHONE_VER1`)** là hệ thống thương mại điện tử bán lẻ điện thoại và phụ kiện chính hãng, xây dựng theo mô hình **Spring MVC + JSP** kết hợp **REST API** và kiến trúc **Polyglot Persistence** (kết hợp CSDL quan hệ, NoSQL và Vector DB).

### Công nghệ cốt lõi
- **Nền tảng:** Java 17, Spring Boot `4.1.1` (đóng gói WAR, Embedded Tomcat).
- **Web & Giao diện:** Spring WebMVC, JSP + JSTL (`jakarta.tags.core`), Bootstrap 5, CSS Design Tokens (`tokens.css`, `theme.css`, `store.css`, `retail.css`, `admin.css`), Progressive Web App (Service Worker `sw.js`, `manifest.json`, IndexedDB `offline-db.js`).
- **Bảo mật:** Spring Security (Form Login, BCrypt, CSRF, `SessionRegistry` quản lý phiên đăng nhập).
- **Dữ liệu đa tầng:**
  - **MariaDB** (Spring Data JPA / Hibernate, Flyway Migrations `V1`–`V8`; profile `demo` dùng H2 in-memory).
  - **MongoDB** (Spring Data MongoDB) lưu sự kiện hành vi người dùng (`user_events`), thống kê ngày (`UserEventDailyStats`) và cache embedding (`product_embeddings`).
  - **Milvus** (`milvus-sdk-java` 2.3.4) tìm kiếm tương đồng vector 1536 chiều cho gợi ý sản phẩm thông minh.
- **Tích hợp & Tiện ích:** Spring AI Core `1.0.0-M6` (`OpenAiCompatibleChatModel`), VNPay Sandbox, Giao Hàng Nhanh (GHN), Cloudinary, OpenPDF `2.0.3` (xuất hóa đơn tiếng Việt), ZXing `3.5.3` (tạo QR thanh toán), Caffeine Cache, Spring Boot Actuator + Micrometer (`@Timed`).

```mermaid
flowchart TB
    Client["Trình duyệt / Mobile PWA<br/>(JSP, Bootstrap 5, sw.js, IndexedDB)"]
    Security["Spring Security Filter Chain<br/>(CSRF, RBAC USER/ADMIN, SessionRegistry)"]
    Controllers["Tầng Controller<br/>Storefront MVC | Admin MVC | REST APIs"]
    Services["Tầng Service<br/>Catalog | Order & Pricing | Payment | Loyalty | AI & Vector | Tracking"]
    
    MariaDB[("MariaDB (OLTP)<br/>Users, Products, Orders, Promotions, Refunds, ChatMemory")]
    MongoDB[("MongoDB<br/>UserEvents, DailyStats, ProductEmbeddings")]
    Milvus[("Milvus Vector DB<br/>Vector 1536-dim")]
    External["Dịch vụ ngoài<br/>VNPay | GHN | Cloudinary | SMTP Mail | OpenAI/Groq"]

    Client --> Security --> Controllers --> Services
    Services --> MariaDB
    Services --> MongoDB
    Services --> Milvus
    Services --> External
```

---

## 2. Phân tích các Module quan trọng

### Module 1: Xác thực, Phân quyền & Bảo mật tài khoản (`Auth & Security`)
- **Chức năng:** Đăng ký, đăng nhập (bằng Email hoặc Số điện thoại), xác thực email, quên mật khẩu / đặt lại mật khẩu, quản lý phiên đăng nhập.
- **Thành phần chính:**
  - Controllers: `AuthController`, `AccountRecoveryController`, `AccountController`.
  - Services: `UserService`, `AccountTokenService`, `CustomUserDetailsService`, `AccountService`.
  - Config & Entities: `SecurityConfig`, `User`, `Role`, `AccountToken`, `Address`.
- **Cơ chế kỹ thuật:**
  - Mật khẩu băm bằng `BCryptPasswordEncoder` (giới hạn 72 byte UTF-8).
  - Token xác thực email (hạn 24h) và đặt lại mật khẩu (hạn 15 phút) chỉ lưu **digest băm** trong DB, giới hạn tần suất gửi lại 60 giây, dùng `PESSIMISTIC_WRITE` khóa user khi tiêu thụ token để chống race condition.
  - Khi đổi/reset mật khẩu hoặc bị Admin khóa tài khoản (`AdminUserService`), hệ thống tự động vô hiệu hóa toàn bộ session đang hoạt động qua `SessionRegistry.expireNow()`.
  - Phân quyền chặt chẽ: `/admin/**`, `/actuator/**` yêu cầu `ROLE_ADMIN`; `/checkout/**`, `/orders/**`, `/account/**` yêu cầu đăng nhập.

---

### Module 2: Danh mục, Sản phẩm & Trải nghiệm cửa hàng (`Catalog & Storefront`)
- **Chức năng:** Hiển thị trang chủ, tìm kiếm/lọc đa tiêu chí (hãng, danh mục, khoảng giá, RAM, bộ nhớ, màu sắc, loại điện thoại/phụ kiện, còn hàng, mục đích sử dụng), chi tiết sản phẩm, so sánh sản phẩm, wishlist, đánh giá (Review) và tư vấn mua hàng.
- **Thành phần chính:**
  - Controllers: `HomeController`, `ProductController`, `ComparisonController`, `WishlistController`, `OfferController`, `DiscoveryController`.
  - Services: `StorefrontCatalogService`, `CatalogService`, `CatalogFilter`, `ComparisonService`, `ReviewService`, `WishlistService`, `ProductMediaService`, `ProductImageStorageService`, `StoreExperienceService`.
  - Entities: `Product`, `ProductVariant`, `ProductMedia`, `Category`, `Review`, `WishlistEntry`, `CampaignBanner`, `StoreExperience`, `Consultation`.
- **Cơ chế kỹ thuật:**
  - Tách biệt đọc storefront (`StorefrontCatalogService` với `@Transactional(readOnly = true)`) và ghi quản trị (`CatalogService` có `@CacheEvict`).
  - Xử lý **N+1 Query** bằng `@EntityGraph` (`ProductRepository.findActiveDetailById`, `ReviewRepository`, `OrderRepository`) và `@BatchSize(size = 32)`.
  - **Caffeine Cache** cho dữ liệu ít biến động: `brands`, `colors`, `storage`, `ram`, `categories` (TTL 30 phút), `storePolicy` (TTL 60 phút), `promotions` (TTL 5 phút).
  - Chỉ khách hàng có đơn hàng ở trạng thái `DELIVERED` mới được quyền đánh giá sản phẩm (`ReviewService.canReview`).

---

### Module 3: Giỏ hàng, Đặt hàng & Tính giá (`Cart, Checkout & Pricing`)
- **Chức năng:** Thêm/cập nhật/xóa giỏ hàng theo biến thể (`ProductVariant`), kiểm tra tồn kho, áp mã giảm giá, đổi điểm thưởng Loyalty, chọn địa chỉ chuẩn 2 cấp (Tỉnh/Phường từ `vietnam-addresses.json`), ước tính phí/thời gian giao hàng và đặt hàng.
- **Thành phần chính:**
  - Controllers: `CartController`, `CheckoutController`, `AddressDirectoryController`.
  - Services: `OrderService`, `PricingService`, `AddressDirectory`.
  - DTOs & Entities: `Cart`, `CartItem`, `CheckoutForm`, `CheckoutQuote`, `Order`, `OrderDetail`, `OrderEvent`, `StorePolicy`.
- **Cơ chế kỹ thuật:**
  - Chống đặt trùng (double-submit) bằng cặp `CHECKOUT_TOKEN` / `LAST_CHECKOUT_TOKEN` kết hợp `synchronized (session)`.
  - Chống bán vượt tồn kho (overselling) & deadlock bằng **Pessimistic Lock** (`variants.lockAll(variantIds)`) sắp xếp theo `variantId` tăng dần.
  - Tự động phát hiện thay đổi giá sản phẩm hoặc trạng thái ngừng kinh doanh tại thời điểm bấm đặt hàng và yêu cầu khách xác nhận lại.

---

### Module 4: Khuyến mãi & Khách hàng thân thiết (`Promotions & Loyalty`)
- **Chức năng:** Quản lý mã giảm giá (theo phần trăm hoặc số tiền cố định, giới hạn giảm tối đa, giới hạn lượt dùng, mỗi khách dùng 1 lần/đơn chưa hủy, phạm vi theo hãng/SKU/combo bắt buộc), cấu hình chính sách miễn phí vận chuyển, tích điểm và đổi điểm khi mua hàng.
- **Thành phần chính:**
  - Controllers: `AdminPromotionController`, `OfferController`, `CustomerBenefitsController`.
  - Services: `PromotionService`, `InventoryPromotionService` (gợi ý khuyến mãi cho hàng tồn kho), `LoyaltyService`.
  - Entities: `Promotion`, `LoyaltyEntry`, `StorePolicy`.
- **Cơ chế kỹ thuật:**
  - Lock dòng khuyến mãi (`promotions.lockByCode`) trong transaction đặt hàng để đảm bảo không vượt `usageLimit` khi nhiều người dùng cùng lúc.
  - Sổ cái điểm thưởng (`LoyaltyEntry`) ghi nhận mọi biến động bất biến theo mã tham chiếu duy nhất (`orderId:SPEND`, `orderId:EARN`, `orderId:CANCEL`, `orderId:REFUND:...`): trừ điểm khi đặt, cộng điểm khi giao thành công (`DELIVERED`), hoàn lại điểm đã tiêu khi hủy đơn, và đối soát tỷ lệ điểm khi hoàn tiền một phần/toàn phần.

---

### Module 5: Thanh toán đa kênh (`Payment: COD, VNPay & QR`)
- **Chức năng:** Hỗ trợ thanh toán khi nhận hàng (COD), cổng VNPay Sandbox (tạo URL chữ ký HMAC-SHA512, IPN webhook, Return URL, thanh toán lại hoặc chuyển sang COD) và thanh toán QR đa nền tảng (VietQR, MoMo, ZaloPay, VNPay-QR).
- **Thành phần chính:**
  - Controllers: `PaymentController`, `QrPaymentController`, `QrPaymentStatusController`.
  - Services: `VnPayService`, `QrPaymentService`, `QrPlatform`, `PaymentExpiryJob`.
- **Cơ chế kỹ thuật:**
  - Tạo ảnh QR Base64 bằng ZXing gắn `paymentReference` + `qrToken` + `platform`, có trang quét giả lập trên di động (`/payments/qr/scan`) và polling trạng thái mỗi 2 giây.
  - Job tự động (`PaymentExpiryJob`, chạy mỗi 15 giây) quét và hủy các đơn online quá hạn giữ chỗ (**5 phút** với QR, **15 phút** với VNPay), tự động hoàn trả tồn kho và điểm Loyalty.
  - Xử lý thanh toán trễ (late IPN) nếu khách trả tiền sau khi đơn đã hủy -> gắn trạng thái `REFUND_REQUIRED` để cửa hàng đối soát hoàn tiền, không trừ lại tồn kho.

---

### Module 6: Vận chuyển GHN, Đổi trả, Hoàn tiền & Hóa đơn PDF (`Fulfillment, Refund & Invoice`)
- **Chức năng:** Dự tính phí & thời gian giao hàng GHN, tạo/đồng bộ/hủy vận đơn GHN, quản lý vòng đời đơn hàng, yêu cầu trả hàng, ghi nhận hoàn tiền thủ công có đối soát và xuất hóa đơn PDF.
- **Thành phần chính:**
  - Controllers: `CustomerOrderController`, `AdminOrderController`, `AdminShippingController`, `AdminRetailController`.
  - Services: `GhnClient`, `GhnShippingService`, `OrderService`, `OrderHistoryService`, `RefundService`, `InvoicePdfService`, `DeliveryService`.
  - Entities: `Order`, `OrderEvent`, `Refund`.
- **Cơ chế kỹ thuật:**
  - Quản lý chặt chuyển trạng thái đơn hàng (`OrderStatuses`) và lịch sử từng bước (`OrderEvent`).
  - `RefundService` chỉ cho phép hoàn tiền khi đơn đã `CANCELLED` hoặc `RETURN_RECEIVED` và có trạng thái thanh toán hợp lệ, kiểm soát tổng hoàn không vượt `totalAmount`.
  - `InvoicePdfService` dùng OpenPDF + font `arial.ttf`/`arialbd.ttf` nhúng sẵn xuất hóa đơn tiếng Việt chuẩn Unicode (chặn xuất hóa đơn cho đơn đã hủy).

---

### Module 7: Trợ lý AI & Gợi ý sản phẩm thông minh (`AI Chatbot & Vector Recommendation`)
- **Chức năng:** Chatbot tư vấn mua điện thoại nhớ ngữ cảnh hội thoại, sinh mô tả sản phẩm & điểm nổi bật bằng AI, gợi ý sản phẩm tương đồng theo ngữ nghĩa (Semantic Similarity).
- **Thành phần chính:**
  - Controllers: `AiProductController`, `RecommendationController`.
  - Services: `ChatbotService`, `OpenAiCompatibleChatModel`, `JdbcChatMemory`, `ProductDescriptionService`, `EmbeddingService`, `RecommendationService`, `VectorStoreService`.
  - Config & Jobs: `MilvusConfig`, `VectorIndexJob`.
- **Cơ chế kỹ thuật:**
  - Lưu lịch sử hội thoại theo phiên trong MariaDB qua `JdbcChatMemory` (bảng `ai_chat_memory` từ Flyway `V3`).
  - `RecommendationService` kết hợp **Milvus** (tìm kiếm vector) + **MongoDB** (cache embedding) + **Fallback MariaDB** (khi chưa bật Milvus/OpenAI API key, hệ thống tự động suy luận theo thông số/hãng/tầm giá mà không gây lỗi).

---

### Module 8: Theo dõi hành vi & Phân tích dữ liệu (`Tracking & Analytics`)
- **Chức năng:** Ghi nhận các sự kiện người dùng (`PAGE_VIEW`, `PRODUCT_CLICK`, `ADD_TO_CART`, `PURCHASE`, `SEARCH`, `CHAT_MESSAGE`, `AI_DESCRIPTION_VIEW`), tổng hợp thống kê theo ngày và cảnh báo tồn kho.
- **Thành phần chính:**
  - Controllers: `TrackingController`, `AdminAnalyticsController`.
  - Services: `TrackingService`, `TrackingPersistenceService`, `AnalyticsService`, `InventoryAlertJob`, `SalesReportService`.
  - Entities (MongoDB): `UserEvent`, `UserEventDailyStats`.
- **Cơ chế kỹ thuật:**
  - Ghi log tracking **bất đồng bộ (`@Async`)** qua thread pool riêng (`TrackingAsyncConfig`) để không làm chậm luồng mua hàng chính; mã hóa IP bằng SHA-256 bảo vệ quyền riêng tư.

---

### Module 9: Quản trị hệ thống (`Admin Backoffice`)
- **Chức năng:** Dashboard tổng quan doanh thu/đơn hàng, CRUD & thao tác hàng loạt (`AdminBatch`) cho Sản phẩm, Biến thể, Danh mục, Khuyến mãi, Banner chiến dịch, Người dùng, Yêu cầu hỗ trợ (`SupportRequest`), và đồng bộ ảnh lên Cloudinary.
- **Thành phần chính:** `AdminDashboardController`, `AdminProductController`, `AdminProductMediaController`, `AdminCategoryController`, `AdminOrderController`, `AdminUserController`, `AdminBannerController`, `AdminSupportController`, `AdminSystemController`.

---

### Module 10: PWA Offline & Tối ưu hiệu năng (`PWA & Performance Observability`)
- **Chức năng:** Cho phép người dùng xem lại trang danh mục/sản phẩm đã cache khi mất mạng, hiển thị trang `/offline` và ảnh fallback SVG, chuẩn bị cơ chế đồng bộ thao tác offline (`offline-db.js`, `offline-sync.js`, `CsrfController`), theo dõi hiệu năng hệ thống qua Actuator & Micrometer.
- **Thành phần chính:** `sw.js`, `manifest.json`, `offline.jsp`, `CsrfController`, `ServiceTimingConfig` (`@Timed` qua AspectJ), `CacheConfig` (Caffeine), HikariCP & Hibernate JDBC Batching, HTTP Compression + HTTP/2.

---

## 3. Các luồng nghiệp vụ trọng tâm (Đưa vào báo cáo)

### Luồng 1: Đặt hàng, Trừ kho & Thanh toán đa kênh
1. Khách chọn biến thể sản phẩm -> `POST /cart/add` kiểm tra trạng thái active & tồn kho -> lưu vào `Cart` trong `HttpSession`.
2. Vào `GET /checkout`: hệ thống tải địa chỉ mặc định, sinh `checkoutToken` (UUID) lưu session, tính báo giá (`PricingService.preview` + `LoyaltyService.preview`).
3. Bấm **Đặt hàng** (`POST /checkout/place-order`):
   - **Frontend (`retail.js`):** Khóa nút submit chống bấm nhiều lần.
   - **Backend (`CheckoutController`):** Khóa theo `synchronized(session)`, kiểm tra `checkoutToken` & `lastSubmittedCheckoutToken` để đảm bảo **idempotency** (nếu bấm trùng sẽ redirect về đơn đã tạo, không tạo đơn thứ 2).
   - **Transaction (`OrderService.placeOrder`):**
     - Lock tất cả `ProductVariant` theo thứ tự `id` tăng dần (`PESSIMISTIC_WRITE`).
     - Kiểm tra lại active, tồn kho (`1..99`, `<= stock`) và đối chiếu giá hiện tại.
     - Trừ tồn kho, tạo `Order` + `OrderDetail`, lock & trừ lượt mã khuyến mãi, lock user & trừ điểm Loyalty.
     - Nếu thanh toán `COD` -> sang trang thành công; nếu `VNPAY` -> redirect cổng VNPay (hạn 15 phút); nếu `QR` -> sang trang QR (hạn 5 phút).
     - Sau khi commit thành công (`TransactionSynchronization.afterCommit`), gửi email xác nhận đơn hàng.

### Luồng 2: Vòng đời đơn hàng, Đổi trả & Hoàn tiền

```mermaid
stateDiagram-v2
    [*] --> PENDING: Đặt hàng thành công (Trừ kho & Điểm)
    PENDING --> SHIPPING: Admin giao hàng<br/>(COD hoặc Online đã PAID)
    PENDING --> CANCELLED: Khách/Admin hủy hoặc<br/>PaymentExpiryJob hết hạn<br/>(Hoàn kho & Hoàn điểm đã tiêu)
    SHIPPING --> DELIVERED: Giao thành công<br/>(COD -> PAID, Cộng điểm EARN)
    DELIVERED --> RETURN_REQUESTED: Khách yêu cầu trả hàng<br/>(Đơn đã PAID)
    RETURN_REQUESTED --> RETURN_RECEIVED: Admin xác nhận nhận hàng hoàn<br/>(Nhập lại kho)
    RETURN_REQUESTED --> RETURN_REJECTED: Admin từ chối yêu cầu
    CANCELLED --> [*]: Nếu đã PAID -> REFUND_REQUIRED -> RefundService
    RETURN_RECEIVED --> [*]: RefundService đối soát hoàn tiền & điểm
```

### Luồng 3: Đăng ký, Xác thực Email & Khôi phục mật khẩu
1. Đăng ký (`POST /register`): Kiểm tra email trùng, độ dài mật khẩu (`<= 72` byte), gán quyền `ROLE_USER`, đặt `emailVerified = false` (khi bật xác thực), sinh token SHA-256 gửi link `/verify-email?token=...`.
2. Khi chưa xác thực email: `CustomUserDetailsService` trả về `enabled = false`, Spring Security chặn đăng nhập.
3. Xác thực (`GET` chỉ kiểm tra tính hợp lệ, `POST /verify-email` mới tiêu thụ token): đánh dấu `emailVerified = true` và vô hiệu hóa các token cũ.
4. Đặt lại mật khẩu (`POST /reset-password`): cập nhật mật khẩu BCrypt, vô hiệu hóa token và **thu hồi toàn bộ phiên đăng nhập đang mở** của tài khoản đó.

### Luồng 4: Gợi ý sản phẩm AI & Tracking hành vi
1. Người dùng xem/tìm/mua sản phẩm -> `TrackingController` / `CheckoutController` gọi `TrackingService.track(...)` -> đẩy vào `@Async` executor lưu xuống MongoDB (`UserEvent`) không chặn luồng chính.
2. Khi xem chi tiết sản phẩm, frontend gọi `GET /api/recommendations/...`: hệ thống lấy vector từ MongoDB/Milvus tìm các sản phẩm gần nhất theo ngữ nghĩa; nếu Milvus tắt/lỗi, tự động chuyển sang fallback theo thương hiệu/danh mục/tầm giá trên MariaDB.

---

## 4. Thiết kế Cơ sở dữ liệu & Flyway Migrations

| Phiên bản | Nội dung thay đổi chính |
|---|---|
| `V1__initial_schema.sql` | Khởi tạo các bảng cốt lõi: `users`, `roles`, `user_roles`, `categories`, `products`, `product_variants`, `orders`, `order_details`, `promotions`, `reviews`, `addresses`, `loyalty_entries`, `refunds`, `account_tokens`, `campaign_banners`, `consultations`, `support_requests`, `store_policy`, `store_experience`, `wishlist_entries`. |
| `V2__catalog_and_order_indexes.sql` | Bổ sung các index tối ưu truy vấn tìm kiếm sản phẩm và tra cứu đơn hàng. |
| `V3__chat_memory.sql` | Bổ sung bảng lưu lịch sử hội thoại AI (`JdbcChatMemory`). |
| `V4__payment_qr_columns.sql` | Bổ sung cột `payment_expires_at`, `qr_token`, `payment_channel`, `payment_reference` trên `orders`. |
| `V5__cloudinary_catalog_gallery.sql` | Mở rộng hỗ trợ gallery đa ảnh sản phẩm (`product_media`) và URL Cloudinary. |
| `V6__cloudinary_product_thumbnails.sql` | Hỗ trợ thumbnail Cloudinary cho sản phẩm. |
| `V7__banner_search_keyword.sql` | Bổ sung từ khóa tìm kiếm cho `campaign_banners`. |
| `V8__promotion_points_compatibility.sql` | Bổ sung cơ chế kết hợp/loại trừ giữa mã giảm giá và đổi điểm Loyalty, `required_skus`, `scope_brand`, `scope_skus`. |

---

## 5. Điểm nhấn kỹ thuật & Lưu ý khi bảo vệ báo cáo

### Điểm mạnh nổi bật để nhấn mạnh với hội đồng
1. **Xử lý đồng thời (Concurrency Control) bài bản:** Dùng Pessimistic Lock có sắp xếp ID (`lockAll`) chống overselling & deadlock; `synchronized(session)` + `checkoutToken` chống double-submit; lock user khi thao tác điểm Loyalty và token bảo mật.
2. **Đa mô hình dữ liệu (Polyglot Persistence) có cơ chế Fallback:** MariaDB (ACID cho giao dịch), MongoDB (log hành vi & cache embedding), Milvus (tìm kiếm vector) — khi dịch vụ ngoài (Milvus, OpenAI, GHN, VNPay) chưa cấu hình hoặc gián đoạn, hệ thống vẫn vận hành ổn định nhờ cơ chế fallback.
3. **Ứng dụng sâu hệ sinh thái Spring:** Spring Security, Spring Data JPA (`@EntityGraph`, `@BatchSize`, Specification), Spring Cache (Caffeine), Spring Async, Spring Scheduling (`PaymentExpiryJob`, `InventoryAlertJob`, `VectorIndexJob`), Flyway, Spring AI Core, Spring Boot Actuator & Micrometer.
4. **Nghiệp vụ thực tế chặt chẽ:** Đầy đủ vòng đời đơn hàng, hoàn kho, đối soát hoàn tiền thủ công, tích/trừ/hoàn điểm theo tỷ lệ, hóa đơn PDF Unicode, và tối ưu responsive mobile + PWA offline cache.

### Một số giới hạn hiện tại (Nêu ở mục "Hạn chế & Hướng phát triển")
- Chức năng đồng bộ thao tác offline (`offline-sync.js` gọi `/api/sync/**`) mới hoàn thiện tầng Client (IndexedDB, Service Worker) và `CsrfController`; phần REST endpoint `/api/sync/**` kèm cột `client_request_id` (Flyway `V9`) là hướng phát triển tiếp theo.
- `SessionRegistry` và giỏ hàng đang lưu trong bộ nhớ Tomcat (`in-memory`); khi mở rộng scale-out nhiều instance cần chuyển sang Spring Session Redis.
- Trong `OrderService.placeOrder`, cần bổ sung kiểm tra đơn `0đ` sau khi trừ điểm Loyalty cho cả `VNPAY` và `QR` để chặn chuyển sang cổng thanh toán khi `totalAmount == 0`.
