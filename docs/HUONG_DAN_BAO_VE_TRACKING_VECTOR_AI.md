# Giải thích User Tracking Vector Database và AI trong PTV Mobile

Tài liệu dành cho việc đọc code và trình bày với giảng viên. Nội dung đối chiếu mã nguồn nhánh `khoi-phuc-code` ngày 30/11/2026 và cập nhật tên hàm sau refactor trên nhánh `refactor/vi-clean-code`, tập trung vào quy trình thực hiện, dữ liệu đi qua từng thành phần và lý do thiết kế. Các tình huống và ID sản phẩm trong ví dụ chỉ để minh họa; cần thay bằng dữ liệu của máy khi demo.

Ba chức năng có liên quan nhưng có nhiệm vụ riêng: **tracking ghi nhận hành vi; vector database tìm sản phẩm tương tự; AI tạo nội dung trả lời**. Chatbot hiện chưa gọi Milvus để tìm ngữ cảnh. Hệ thống không tự huấn luyện một mô hình ngôn ngữ từ các lượt click của khách hàng.

## Mục lục

1. [Hiểu kiến trúc tổng thể](#1-hiểu-kiến-trúc-tổng-thể)
2. [User Tracking từ thao tác đến dữ liệu](#2-user-tracking-từ-thao-tác-đến-dữ-liệu)
3. [Dữ liệu tracking được sử dụng như thế nào](#3-dữ-liệu-tracking-được-sử-dụng-như-thế-nào)
4. [Vector và embedding dễ hiểu](#4-vector-và-embedding-dễ-hiểu)
5. [Quy trình lập chỉ mục sản phẩm](#5-quy-trình-lập-chỉ-mục-sản-phẩm)
6. [Quy trình gợi ý sản phẩm](#6-quy-trình-gợi-ý-sản-phẩm)
7. [AI và quy trình chatbot](#7-ai-và-quy-trình-chatbot)
8. [AI mô tả và so sánh sản phẩm](#8-ai-mô-tả-và-so-sánh-sản-phẩm)
9. [Mối liên hệ và các trường hợp lỗi](#9-mối-liên-hệ-và-các-trường-hợp-lỗi)
10. [Cấu hình và cách demo](#10-cấu-hình-và-cách-demo)
11. [Câu hỏi bảo vệ và cách giải thích](#11-câu-hỏi-bảo-vệ-và-cách-giải-thích)
12. [Bài trình bày mẫu](#12-bài-trình-bày-mẫu)
13. [Bản đồ mã nguồn và bài tự luyện](#13-bản-đồ-mã-nguồn-và-bài-tự-luyện)

## 1. Hiểu kiến trúc tổng thể

### 1.1. Mỗi phần giải quyết bài toán gì

Giả sử khách A tìm điện thoại chơi game, mở một mẫu máy rồi hỏi chatbot về pin:

- Tracking lưu các dấu vết như tìm kiếm, xem sản phẩm và hỏi chatbot.
- Phần phân tích dùng những dấu vết đó để thống kê hoặc suy ra nhóm quan tâm bằng quy tắc.
- Recommendation lấy một sản phẩm làm mốc và tìm những sản phẩm tương tự.
- Chatbot ghép câu hỏi, thông tin sản phẩm, chính sách và lịch sử hội thoại để tạo câu trả lời.

Không phải mọi bước đều cần gọi AI bên ngoài. Tracking không cần LLM; cá nhân hóa trang chủ hiện dùng quy tắc; recommendation có phương án dự phòng bằng MariaDB; chatbot có câu trả lời dự phòng khi không gọi được mô hình.

### 1.2. Vai trò ba hệ lưu trữ

| Nơi lưu | Dữ liệu trong dự án | Vai trò |
| --- | --- | --- |
| MariaDB | Sản phẩm, biến thể, tài khoản, đơn hàng, `chat_memory_messages` và các bảng nghiệp vụ | Nguồn dữ liệu nghiệp vụ chính; đồng thời lưu lịch sử chat bằng JDBC. |
| MongoDB | `user_events`, `user_event_daily_stats`, `product_embeddings` | Lưu sự kiện, số liệu tổng hợp và cache vector kèm metadata. |
| Milvus | Collection `product_embeddings`, gồm `product_id` và `embedding` | Tìm các vector gần nhau để lấy ID sản phẩm tương tự. |

Hai nơi cùng tên `product_embeddings` không phải cùng một collection vật lý. MongoDB giữ bản cache có `contentHash`, `provider`, thời điểm cập nhật; Milvus giữ dữ liệu phục vụ tìm kiếm vector. Không có khóa ngoại tự động nối Milvus với MariaDB; ứng dụng nối bằng ID sản phẩm.

```mermaid
flowchart TD
    Browser[Trình duyệt] --> Tracking[API và interceptor tracking]
    Tracking --> Worker[Tracking worker]
    Worker --> Events[(MongoDB user_events)]
    Events --> Analytics[Thống kê và cá nhân hóa theo quy tắc]
    Browser --> Recommendation[RecommendationService]
    SQL[(MariaDB)] --> Recommendation
    Recommendation <--> Cache[(MongoDB cache embedding)]
    Recommendation <--> Milvus[(Milvus vector index)]
    Browser --> Chat[ChatbotService]
    SQL --> Chat
    Knowledge[Tệp chính sách] --> Chat
    Chat --> Provider[API mô hình OpenAI compatible]
    Chat --> Memory[(MariaDB chat_memory_messages)]
```

### 1.3. Các khái niệm dễ nhầm

| Khái niệm | Hiểu đúng trong dự án |
| --- | --- |
| Tracking | Thu thập sự kiện, không tự quyết định giao dịch đã thu tiền. |
| Analytics | Tổng hợp và áp dụng công thức/quy tắc trên dữ liệu. |
| Embedding | Biểu diễn sản phẩm bằng một dãy số. |
| Vector database | Lưu và tìm các dãy số tương tự; không tự sinh văn bản. |
| LLM | Mô hình nhận messages/prompt và trả nội dung ngôn ngữ. |
| Cache | Giữ kết quả để hạn chế tính hoặc gọi API lặp. |
| Fallback | Phương án thay thế khi cách chính không sẵn sàng. |
| Reindex | Tạo hoặc đồng bộ lại chỉ mục vector; không phải huấn luyện lại LLM. |

## 2. User Tracking từ thao tác đến dữ liệu

### 2.1. Những file cần mở trước

Đọc theo thứ tự: [tracking.js](../src/main/resources/static/js/tracking.js) → [TrackingController](../src/main/java/iuh/fit/www_phone_ver1/controller/api/TrackingController.java) → [TrackingService](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/TrackingService.java) → [TrackingPersistenceService](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/TrackingPersistenceService.java) → [UserEvent](../src/main/java/iuh/fit/www_phone_ver1/entity/mongo/UserEvent.java).

### 2.2. Các sự kiện và nơi phát sinh

| Sự kiện | Nơi phát sinh chính | Ý nghĩa chính xác |
| --- | --- | --- |
| `PAGE_VIEW` | `TrackingInterceptor` | Yêu cầu GET trên `/products` hoặc `/store` và các đường dẫn con mà interceptor kiểm tra. Không phải mọi trang của website. |
| `PRODUCT_CLICK` | Listener trong `tracking.js`; thẻ gợi ý động có listener riêng | Người dùng nhấn liên kết sản phẩm đã được gắn tracking. |
| `ADD_TO_CART` | Click nút có ID `buy-button` trong `tracking.js` | Tín hiệu bấm nút thêm/mua; không tự chứng minh backend đã thêm thành công. |
| `SEARCH` | Submit form tìm kiếm được nhận diện | Người dùng gửi một từ khóa tìm kiếm. |
| `PURCHASE` | `CheckoutController` sau khi `placeOrder()` trả về thành công | Đơn đã được tạo; ghi theo từng dòng chi tiết, chưa chắc thanh toán thành công. |
| `CHAT_MESSAGE` | `AiProductController.chat()` trong khối `finally` | Một lượt chat đi đến nhánh gọi service, kèm thời lượng và chủ đề; có thể là phản hồi fallback hoặc service gặp lỗi. |
| `AI_DESCRIPTION_VIEW` | `ai-description.js` | Giao diện đã nhận và hiển thị phần mô tả; tên sự kiện không chứng minh nội dung được LLM sinh trực tiếp. |

Nếu giảng viên hỏi vì sao số click và đơn không bằng nhau, cần giải thích rằng đây là các hành vi khác nhau. Một khách có thể xem nhiều lần, click nhưng không mua, hoặc tạo đơn COD chưa giao. Không được dùng số sự kiện `PURCHASE` làm doanh thu đã thu tiền.

### 2.3. Phân biệt hai đường ghi nhận

**Đường từ JavaScript:** Click sản phẩm, tìm kiếm và một số tương tác được trình duyệt gửi về `POST /api/tracking`.

**Đường từ server:** Interceptor ghi lượt xem; Controller đặt hàng ghi sự kiện tạo đơn; Controller AI ghi lượt hỏi. Những đường này gọi `TrackingService` trực tiếp, không cần trình duyệt gọi API tracking lần nữa.

```mermaid
sequenceDiagram
    participant U as Khách hàng
    participant J as tracking.js
    participant C as TrackingController
    participant S as TrackingService
    participant P as Worker persist
    participant M as MongoDB
    U->>J: Click sản phẩm
    J->>C: POST /api/tracking với JSON
    C->>S: Lấy visitor ID và chuyển sự kiện
    S->>S: Kiểm tra loại sự kiện và lọc dữ liệu
    S-->>P: Giao việc qua trackingExecutor
    C-->>J: HTTP 204
    P->>M: Lưu UserEvent
```

Hai nhánh response và lưu nền có thể hoàn tất theo thứ tự khác nhau. Sơ đồ nhấn mạnh rằng request không chờ MongoDB lưu xong; không bảo đảm worker luôn bắt đầu sau HTTP 204.

### 2.4. Bước 1: trình duyệt gửi JSON

`tracking.js` dùng `fetch`, `Content-Type: application/json`, `credentials: same-origin` và `keepalive: true`.

Ví dụ cấu trúc request:

```json
{
  "eventType": "PRODUCT_CLICK",
  "productId": 10,
  "pageUrl": "/products"
}
```

`credentials` cho phép gửi cookie cùng nguồn. `keepalive` hỗ trợ gửi yêu cầu khi người dùng đang rời trang, nhưng không phải cơ chế giao nhận bảo đảm: đóng trình duyệt, lỗi mạng hoặc giới hạn của trình duyệt vẫn có thể làm mất sự kiện.

Hàm được gán vào `window.trackEvent` để các script khác có thể dùng. Ví dụ, thẻ sản phẩm tạo động trong `recommendation.js` tự gắn listener vì listener ban đầu của `tracking.js` chỉ được gắn cho các phần tử tìm thấy khi `DOMContentLoaded` chạy.

### 2.5. Bước 2: xác định người truy cập bằng ptv_sid

[TrackingSession](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/TrackingSession.java) đọc cookie `ptv_sid`. Nếu cookie chứa UUID hợp lệ, code dùng lại; nếu chưa có thì tạo UUID và gửi cookie mới về trình duyệt.

Cookie có thời hạn một năm, path `/`, `HttpOnly`; cờ `Secure` được đặt theo `request.isSecure()`.

Phân biệt ba định danh:

| Định danh | Vai trò |
| --- | --- |
| `ptv_sid` | Liên kết hành vi và hội thoại của cùng một browser profile theo cookie. |
| Session xác thực của ứng dụng | Duy trì trạng thái đăng nhập do Spring Security quản lý. |
| `userId` | ID tài khoản trong MariaDB nếu request đã xác thực và worker tra được tài khoản. |

`ptv_sid` không phải mật khẩu hay token xác thực. Cùng một người dùng trên hai trình duyệt có thể có hai ID; xóa cookie cũng có thể tạo ID mới. Vì tồn tại lâu, tên trường `sessionId` trong sự kiện không đồng nghĩa một phiên truy cập ngắn hay một người thật duy nhất. UUID hợp lệ cũng không phải bằng chứng cookie do server ký hoặc người dùng không thể thay đổi nó.

### 2.6. Bước 3: kiểm tra và làm sạch ở TrackingService

Method `track()` thực hiện:

1. Chỉ nhận bảy loại sự kiện trong allowlist; chuẩn hóa tên bằng `trim()` và chữ hoa.
2. Tạo `UserEvent`, gán sản phẩm, từ khóa và thời điểm phía server.
3. Chỉ nhận `pageUrl` bắt đầu bằng `/`; bỏ query và fragment, giới hạn phần đường dẫn tối đa 512 ký tự.
4. Chỉ giữ metadata `durationMs`, `quantity` nếu là số; `topic` chỉ được giữ khi là đối tượng `ChatTopic` phía Java.
5. Băm IP bằng SHA-256, ghi User-Agent.
6. Lấy tên tài khoản đang xác thực từ `SecurityContextHolder` ngay trong request thread.
7. Chuyển event và tên tài khoản sang worker.

Vì `topic` cần là enum Java, client gửi một chuỗi JSON tên `topic` không tự có tác dụng như trường do Controller AI tạo bằng `ChatTopic.classify(...)`.

Việc bỏ query giúp hạn chế lưu các tham số nhạy cảm trong URL. Tuy nhiên, không được nói dữ liệu tracking đã hoàn toàn ẩn danh: code vẫn có `userId`, từ khóa và User-Agent; băm IP không bảo đảm không thể suy đoán IP. Code còn tin header `X-Forwarded-For` khi có header này, nên môi trường thực cần cấu hình proxy đáng tin cậy. Không thấy TTL hoặc chính sách xóa dữ liệu tự động trong entity này.

### 2.7. Bước 4: lưu bằng worker riêng

`TrackingPersistenceService.persist()` có:

```java
@Async("trackingExecutor")
public void persist(UserEvent event, String authenticatedEmail)
```

Nếu có email đã xác thực, worker tìm `User` trong MariaDB và gán `userId`; sau đó gọi `events.save(event)` để lưu MongoDB. Email được lấy trước khi chuyển thread vì không nên giả định thread nền tự có cùng SecurityContext với request.

[TrackingAsyncConfig](../src/main/java/iuh/fit/www_phone_ver1/config/TrackingAsyncConfig.java) cấu hình pool tracking: core 2, max 4, hàng đợi 1.000 task. Pool thường dùng core thread và đưa task vào hàng đợi trước khi mở rộng đến max khi cần; không phải luôn có bốn thread chạy.

Việc tách sang một bean khác còn giúp lời gọi đi qua proxy Spring để `@Async` có tác dụng. Theo [tài liệu Spring về thực thi bất đồng bộ](https://docs.spring.io/spring-framework/reference/integration/scheduling.html), tác vụ được giao cho executor; lời gọi nội bộ trong cùng bean không đi qua proxy theo cơ chế mặc định.

### 2.8. HTTP 204 có chứng minh đã lưu không

Không. `TrackingController` trả 204 sau lời gọi service và không dùng kết quả boolean của `track()` để đổi status. Loại sự kiện sai hoặc task bị từ chối vẫn có thể nhận 204. Worker cũng bắt lỗi database/MongoDB và ghi log thay vì báo ngược về request.

Ngay cả `track()` trả `true` cũng chỉ cho biết đã giao được lời gọi cho worker, không xác nhận MongoDB đã ghi bền vững. Hàng đợi nằm trong RAM, không phải Kafka/RabbitMQ; chưa có bảo đảm giao nhận, retry bền vững hay chống trùng cho mỗi event.

### 2.9. Một bản ghi lưu những gì

`UserEvent` ánh xạ tới MongoDB collection `user_events`:

| Trường | Ý nghĩa |
| --- | --- |
| `id` | ID document. |
| `sessionId` | Visitor ID từ cookie. |
| `userId` | ID tài khoản nếu xác định được. |
| `eventType`, `productId` | Loại hành vi và sản phẩm liên quan nếu có. |
| `keyword`, `pageUrl` | Từ khóa và đường dẫn đã xử lý. |
| `meta` | Một số dữ liệu bổ sung nằm trong allowlist. |
| `createdAt` | Thời điểm tạo event phía server. |
| `ipHash`, `userAgent` | IP đã băm và thông tin trình duyệt. |

Entity có các annotation `@Indexed`; muốn khẳng định index đã tồn tại trên máy đang demo cần kiểm tra database thực tế, không chỉ nhìn annotation.

### 2.10. Cách trình bày trong khoảng một phút

> Khi người dùng thao tác, JavaScript hoặc Controller tạo một sự kiện. Hệ thống gắn visitor ID từ cookie ptv_sid, kiểm tra loại sự kiện và lọc dữ liệu. Service chuyển việc lưu sang trackingExecutor để yêu cầu chính không phải chờ MongoDB. Worker bổ sung userId nếu người dùng đã đăng nhập rồi lưu vào user_events. Dữ liệu phục vụ thống kê và cá nhân hóa. Đây là cơ chế ghi nhận cố gắng tối đa, chưa bảo đảm mọi sự kiện đều được lưu, và sự kiện tạo đơn không đồng nghĩa giao dịch đã thu tiền.

## 3. Dữ liệu tracking được sử dụng như thế nào

### 3.1. Tổng hợp theo ngày trước khi vẽ biểu đồ

[DailyTrackingStats](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/DailyTrackingStats.java) đọc `user_events`, tổng hợp và ghi `user_event_daily_stats`.

Luồng thực hiện:

1. Scheduler mặc định bắt đầu sau 5 giây, sau đó chạy lại với fixed delay 60 giây.
2. Chọn ngày theo `Asia/Ho_Chi_Minh`, cập nhật hôm nay và hôm qua.
3. Gom các sự kiện `PAGE_VIEW`, `PRODUCT_CLICK`, `ADD_TO_CART`, `SEARCH` theo ngày, loại, sản phẩm và từ khóa.
4. Chuẩn hóa từ khóa, ghép ID danh mục từ MariaDB cho dữ liệu sản phẩm.
5. Lưu tổng lượt xem/click/thêm giỏ, số liệu theo sản phẩm và từ khóa.
6. Lần đầu còn tìm các ngày lịch sử chưa có summary để bổ sung.

`rulesVersion` và thời điểm tính giúp quản lý bản tổng hợp; code có xử lý xung đột cập nhật. Dashboard đọc summary thay vì luôn quét toàn bộ raw event. Do xử lý nền và tổng hợp theo chu kỳ, dữ liệu biểu đồ không phải tức thời tuyệt đối.

### 3.2. Đọc đúng các chỉ số dashboard

[AnalyticsService.report()](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/AnalyticsService.java) kết hợp dữ liệu từ nhiều nơi:

| Chỉ số | Nguồn và cách tính |
| --- | --- |
| Lượt xem, click, thêm giỏ | Tổng hợp từ các daily summary. |
| `conversionRate` | `cartAdds / clicks * 100`, mẫu số 0 thì trả 0. Đây là tỷ lệ thêm giỏ trên click. |
| Số đơn | `OrderRepository.countByOrderDateBetween()` ở MariaDB; không tự giới hạn đơn đã trả tiền hoặc loại đơn hủy. |
| Khách mới | Gom raw event theo visitor ID, lấy lần PAGE_VIEW đầu tiên rồi xét có thuộc khoảng ngày không. |
| Lượt hỏi chatbot | Đếm event `CHAT_MESSAGE` trong khoảng ngày. |
| Câu hỏi chat gần đây | Đọc message loại user từ bảng `chat_memory_messages` của MariaDB. |

Ví dụ 100 click và 20 lần thêm giỏ cho chỉ số 20%, không có nghĩa 20% khách đã thanh toán. Số khách mới là định danh cookie mới theo dữ liệu đang lưu, không phải kết quả xác minh người thật.

Trang [AdminAnalyticsController](../src/main/java/iuh/fit/www_phone_ver1/controller/admin/AdminAnalyticsController.java) ở `/admin/analytics`, có bộ lọc ngày, top sản phẩm, từ khóa, phân tích chat và xuất CSV. Quyền ADMIN được kiểm tra bởi SecurityConfig.

### 3.3. Cảnh báo tồn kho là công thức, không phải mô hình học máy

`forecastStockoutRisk()` kết hợp tương tác MongoDB với tồn kho và nhu cầu đặt hàng MariaDB. Code xét hai ngày gần nhất và 14 ngày trước đó:

```text
Nhu cầu dự kiến cho 48 giờ
  = 0,7 × số lượng đặt trong 2 ngày gần nhất
  + 0,3 × (số lượng đặt trong 14 ngày trước đó / 7)
```

Chia 7 để đưa cửa sổ 14 ngày về mức tương đương hai ngày. Những đơn đã hủy bị loại khỏi truy vấn nhu cầu; không được gọi đây là số máy đã giao thành công.

Code có các cảnh báo hết hàng, nguy cơ cao khi nhu cầu dự kiến đạt tồn kho hoặc tồn thấp kèm lượt xem tăng mạnh, và nhiều lượt xem nhưng chưa thêm giỏ. Đây là các quy tắc do lập trình viên viết, không có bước train một mô hình dự báo. Một sản phẩm có thể đáp ứng nhiều điều kiện cảnh báo.

`InventoryAlertJob` mặc định xét gửi cảnh báo mỗi giờ sau lần trễ đầu 60 giây, nhưng chỉ thực hiện khi có địa chỉ nhận cấu hình. Bộ nhớ chống gửi lặp 24 giờ nằm trong RAM, mất khi khởi động lại. Email cũng có thể chỉ được lưu local khi SMTP tắt.

### 3.4. Hai cách cá nhân hóa trang chủ

**Cách 1 — suy ra nhóm quan tâm từ tracking:** [HomePersonalization](../src/main/java/iuh/fit/www_phone_ver1/service/catalog/HomePersonalization.java) đọc tối đa 30 event gần nhất trong 30 ngày của visitor ID, xét VIEW/CLICK/SEARCH. Code cộng điểm theo keyword hoặc tag sản phẩm cho CAMERA, GAMING, BUDGET; click có trọng số 2, các loại còn lại 1. Không đọc được MongoDB thì trả nhóm DEFAULT.

**Cách 2 — gợi ý theo sản phẩm vừa xem:** [HomeController](../src/main/java/iuh/fit/www_phone_ver1/controller/store/HomeController.java) lấy sản phẩm vừa xem trong HttpSession và gọi `RecommendationService.recommend(..., 4)` để tìm các sản phẩm tương tự.

Hai cách này không phải cùng một thuật toán. Một bên dùng lịch sử MongoDB và quy tắc cộng điểm, bên còn lại dùng sản phẩm mốc cùng luồng recommendation. Chưa có collaborative filtering dựa trên ma trận nhiều người dùng và sản phẩm.

## 4. Vector và embedding dễ hiểu

### 4.1. Vector là gì

Vector là một dãy số, chẳng hạn `[0.2, -0.5, 0.1]`. Trong tìm kiếm sản phẩm, nó được dùng để biểu diễn đặc điểm của sản phẩm theo một cách có thể so sánh bằng toán học. Ví dụ ba chiều chỉ để hình dung; code mặc định dùng 1.536 chiều.

Không nên giải thích rằng chiều 1 chắc chắn là camera, chiều 2 chắc chắn là pin. Với embedding từ mô hình, các chiều là đặc trưng học được; với local vector của dự án, nhiều đặc trưng được băm vào các vị trí và có thể va chạm.

### 4.2. Dữ liệu đầu vào để tạo vector

[EmbeddingService.toText()](../src/main/java/iuh/fit/www_phone_ver1/service/ai/EmbeddingService.java) tạo chuỗi từ loại sản phẩm, hãng, tên, chip, màn hình, camera, pin, hệ điều hành, tag nhu cầu, phần mô tả rút gọn và giá.

Ví dụ minh họa:

```text
loai:PHONE | hang:Samsung | ten:Mẫu A | chip:Chip X |
camera:50MP | pin:5000mAh | nhucau:GAMING | gia:10000000
```

Đây là dữ liệu sản phẩm, không phải toàn bộ lịch sử click của người dùng. Một sản phẩm mốc được biểu diễn thành vector để tìm các sản phẩm có vector gần nó.

### 4.3. Có hai cách tạo vector

| Cách | Thực hiện | Giới hạn |
| --- | --- | --- |
| Remote embedding | Gửi chuỗi sản phẩm tới endpoint `/embeddings`, mặc định model cấu hình `text-embedding-3-small`. | Cần key phù hợp, mạng và output đúng số chiều. |
| Local fallback | Tách đặc trưng, băm có dấu vào mảng số, cộng trọng số và chuẩn hóa. | Thuật toán xác định do nhóm lập trình; không tương đương khả năng hiểu ngôn ngữ của mô hình embedding. |

Local vector đặt trọng số theo loại, hãng, tên, chip, tag và các đặc điểm khác. Giá được chia thành nhóm khoảng 3 triệu đồng, kèm đóng góp cho nhóm lân cận. Đặc trưng từ token và các cụm ba ký tự được băm bằng FNV-1a vào vị trí trong mảng. Cùng đầu vào và cấu hình sẽ cho cùng kết quả; đây không phải vector ngẫu nhiên mỗi lần gọi.

### 4.4. Chuẩn hóa vector và phép đo IP

`normalize()` đưa vector về độ dài gần bằng 1 bằng cách chia từng phần tử cho căn tổng bình phương. Với hai vector đã chuẩn hóa, tích vô hướng IP bằng cosine similarity:

```text
IP(a, b) = a1*b1 + a2*b2 + ... + an*bn
cosine(a, b) = IP(a, b) / (độ dài a * độ dài b)
```

Khi hai độ dài đều bằng 1, hai giá trị bằng nhau. Milvus được cấu hình metric `IP`, không phải mặc định một phép so sánh tên sản phẩm.

Số chiều bằng nhau chỉ là điều kiện kỹ thuật. Vector từ hai model/provider khác nhau vẫn có thể không cùng ý nghĩa, nên không thể trộn chúng chỉ vì đều dài 1.536.

### 4.5. Hash khác vector ở đâu

`contentHash()` tạo SHA-256 từ provider, model identifier, dimension và chuỗi sản phẩm. Hash giúp nhận biết dữ liệu/cấu hình đã thay đổi; không dùng để tính sản phẩm giống nhau. Vector phục vụ tìm tương đồng; hash phục vụ kiểm tra tính hợp lệ của cache.

## 5. Quy trình lập chỉ mục sản phẩm

### 5.1. Phân biệt khởi tạo collection và lập chỉ mục dữ liệu

Khởi tạo collection là chuẩn bị cấu trúc và index Milvus. Lập chỉ mục dữ liệu là lấy từng sản phẩm, tạo vector rồi đồng bộ vector. Collection tồn tại không có nghĩa toàn bộ sản phẩm đã có vector.

[MilvusConfig](../src/main/java/iuh/fit/www_phone_ver1/config/MilvusConfig.java) chỉ tạo client khi `app.milvus.enabled=true`. [VectorStoreService](../src/main/java/iuh/fit/www_phone_ver1/service/vector/VectorStoreService.java) nhận client bằng `ObjectProvider`, nên vẫn tồn tại khi không có client và trả trạng thái không khả dụng để luồng gợi ý dùng fallback.

### 5.2. ensureCollection thực hiện những gì

`@PostConstruct` gọi `ensureCollection()` sau khi bean được tạo. Method cũng được thử lại khi kiểm tra khả dụng nếu chưa sẵn sàng và đã hết cooldown.

1. Kiểm tra có client và có đang trong thời gian tạm ngừng thử lại không.
2. Hỏi Milvus collection đã tồn tại chưa.
3. Nếu chưa có, tạo collection với `product_id` kiểu Int64 làm khóa chính, không tự sinh ID, và `embedding` kiểu FloatVector.
4. Tạo index `IVF_FLAT`, metric `IP`, `nlist=64`.
5. Nếu collection đã có, kiểm tra dimension trong schema với cấu hình.
6. Load collection để phục vụ tìm kiếm, rồi đánh dấu `collectionReady=true` nếu thành công.

IVF_FLAT chia không gian vector thành các nhóm để thu hẹp phần cần tìm; trong mỗi nhóm giữ vector không nén. `nlist` là số nhóm, `nprobe` là số nhóm xét khi tìm. Tăng số nhóm được xét thường tăng khả năng tìm đúng láng giềng nhưng cần thêm thời gian; cấu hình hiện tại chưa chứng minh đã tối ưu cho mọi dữ liệu. Xem [tài liệu IVF_FLAT của Milvus](https://milvus.io/docs/ivf-flat.md).

Khi tìm kiếm, code đặt `nprobe=16`, dùng consistency level `BOUNDED`. Không nên giải thích đây là quét toàn bộ vector hoặc luôn trả kết quả chính xác tuyệt đối ngay sau mọi cập nhật.

### 5.3. Những lúc nào dữ liệu được reindex

| Cách kích hoạt | Điều kiện |
| --- | --- |
| Gọi `POST /api/recommendations/reindex` | Cần ADMIN và CSRF theo cấu hình Security. |
| Job định kỳ `VectorIndexJob` | Bean chỉ có khi `app.recommendation.reindex-enabled=true`; cron mặc định `0 0 2 * * *`. |
| Warmup lúc ứng dụng sẵn sàng | Job phải được bật và `index-on-startup=true`. |
| Sự kiện thay đổi catalog | Những nhánh code phát `ProductCatalogChangedEvent` được listener xử lý sau commit, bất đồng bộ. |
| Khi xem gợi ý một sản phẩm | Có thể tạo/cập nhật embedding sản phẩm mốc nếu Milvus khả dụng và cache không còn phù hợp. |

Cron vector không khai báo `zone` ngay trên annotation, nên không tự khẳng định đó là 02:00 giờ Việt Nam ở mọi môi trường. Phân biệt với daily tracking đã có `BUSINESS_ZONE` cụ thể trong code.

### 5.4. Luồng reindexAll từng bước

```mermaid
flowchart TD
    Start[Admin hoặc job gọi reindexAll] --> Guard[AtomicBoolean kiểm tra đang chạy]
    Guard --> Products[Lấy sản phẩm status bằng 1 từ MariaDB]
    Products --> Hash[Tính contentHash và provider hiện tại]
    Hash --> Cache{Cache MongoDB còn hợp lệ?}
    Cache -->|Có| Reuse[Dùng vector cache]
    Cache -->|Không| Embed[Tạo embedding remote hoặc local]
    Embed --> Space{Provider đầu ra đúng mong đợi?}
    Space -->|Không| Fail[Không ghi vector khác không gian]
    Space -->|Có| Store[Lưu cache nếu có thể]
    Store --> Reuse
    Reuse --> Milvus{Milvus được cấu hình và khả dụng?}
    Milvus -->|Có| Upsert[Upsert bằng product_id]
    Milvus -->|Tắt| CacheOnly[Đếm xử lý embedding không cần Milvus]
    Milvus -->|Cấu hình nhưng lỗi| Failed[Đếm thất bại đồng bộ]
    Upsert --> Prune[Dọn các ID cache không còn active]
    CacheOnly --> Prune
    Failed --> Prune
    Fail --> Prune
    Prune --> Summary[Trả summary và bỏ cờ đang chạy]
```

Sơ đồ gom thao tác của nhiều sản phẩm để dễ đọc; code thực tế lặp qua từng sản phẩm rồi mới dọn dữ liệu cũ.

`AtomicBoolean.compareAndSet(false, true)` ngăn hai lần reindex cùng chạy trong một instance ứng dụng. Đây không phải khóa phân tán giữa nhiều instance. Khối `finally` đưa cờ về false dù xử lý kết thúc bằng lỗi.

### 5.5. Cache hợp lệ khi nào

`resolveOrIndexEmbedding()` tra document MongoDB bằng ID sản phẩm dạng chuỗi. Cache chỉ được dùng khi cùng lúc đạt các điều kiện:

- `contentHash` khớp dữ liệu và cấu hình hiện tại.
- `provider` khớp provider đang dùng.
- Vector tồn tại và số chiều đúng.

Nếu cache hợp lệ, không cần gọi API để tạo lại vector. Khi yêu cầu đồng bộ Milvus, code vẫn có thể upsert vector cache vào Milvus; cache hit không có nghĩa hoàn toàn không gọi mạng.

Nếu không có cache hoặc cache sai, service gọi `embedWithMetadata()`. Vector mới được lưu vào MongoDB nếu ghi được, và được gửi Milvus khi nhánh đang xử lý yêu cầu đồng bộ. MongoDB không sẵn sàng có thể khiến vector phải tính lại, nhưng không tự bắt buộc toàn bộ recommendation thất bại.

### 5.6. Tại sao phải kiểm tra provider sau khi gọi embedding

Giả sử đang dùng OpenAI embedding nhưng một lần gọi bị timeout. `EmbeddingService` có thể tạo local vector để trả kết quả dự phòng. Nếu đưa vector local đó vào collection chứa vector OpenAI thì phép đo gần nhau mất ý nghĩa, dù cùng dimension.

Vì vậy, `RecommendationService` so provider thực tế với provider mong đợi. Không khớp thì trả `Optional.empty()`, không ghi cache/Milvus bằng vector tạm thay thế. Luồng gợi ý sẽ dùng MariaDB thay vì cố tìm trên các vector không tương thích.

Khi chủ động dùng local ngay từ cấu hình, provider mong đợi là `local-fallback` và vector local được chấp nhận. Ngoài ra, khi đổi hẳn model/provider, cần đồng bộ lại các vector trong index; metadata ở cache không tự bảo đảm mọi vector đã có trong collection Milvus được chuyển đổi đồng loạt.

### 5.7. Upsert, dọn vector và summary

Upsert dùng ID sản phẩm: đã có thì cập nhật, chưa có thì thêm. Khi sản phẩm bị xóa/ngừng bán qua nhánh phát sự kiện, listener gọi xóa embedding; với sản phẩm đang bán, listener tính/cập nhật lại embedding và xóa cache mô tả AI liên quan.

Reindex còn đối chiếu các document cache với tập ID sản phẩm active và dọn ID cũ khỏi MongoDB, đồng thời yêu cầu xóa ở Milvus khi khả dụng. Đây là đồng bộ ở tầng ứng dụng, không có transaction chung cho cả ba database. Mọi thay đổi SQL trực tiếp hoặc đường code không phát event không tự kích hoạt listener; job và reindex là cách hỗ trợ đối soát lại.

Summary gồm `totalProducts`, `indexed`, `failed`, `milvusAvailable`. Khi Milvus tắt, một sản phẩm tạo được vector vẫn có thể tăng `indexed`; vì vậy chỉ nhìn `indexed > 0` chưa đủ kết luận vector đã được lưu vào Milvus. Cần đọc cả trạng thái khả dụng và kiểm tra hệ lưu trữ thực tế.

## 6. Quy trình gợi ý sản phẩm

### 6.1. Bắt đầu từ giao diện

[recommendation.js](../src/main/resources/static/js/recommendation.js) tìm vùng `similar-products`, lấy ID sản phẩm mốc và gọi `GET /api/recommendations/{productId}`. API trả DTO để JavaScript dựng thẻ và carousel. Nếu không tải được hoặc không đủ điều kiện hiển thị carousel, giao diện có nhánh dùng danh sách fallback đã render sẵn hoặc ẩn vùng rỗng.

Phân biệt fallback ở frontend với fallback trong service: service vẫn có thể trả HTTP 200 cùng dữ liệu MariaDB và `source="fallback"`; lúc này request không bị lỗi mạng.

### 6.2. Luồng từ Controller đến dữ liệu trả về

```mermaid
sequenceDiagram
    participant JS as recommendation.js
    participant C as RecommendationController
    participant S as RecommendationService
    participant SQL as MariaDB
    participant E as Cache và EmbeddingService
    participant V as Milvus
    JS->>C: GET recommendations theo productId
    C->>S: recommend(productId, limit)
    S->>SQL: Lấy sản phẩm đang bán
    alt Milvus khả dụng
        S->>E: Lấy hoặc tạo vector sản phẩm mốc
        S->>V: Tìm candidateTopK theo vector
        V-->>S: Danh sách ID ứng viên
    end
    S->>SQL: Kiểm tra ứng viên và bổ sung fallback
    S-->>C: RecommendationResponseDTO
    C-->>JS: HTTP 200 và JSON
```

Chi tiết trong `recommend()`:

1. Giới hạn `limit` về khoảng 1–12, mặc định Controller là 6. Giá trị âm không tự bị trả 400 mà bị đưa lên 1.
2. Lấy sản phẩm mốc từ MariaDB và kiểm tra `status=1`. Không có/đã ngừng bán thì trả rỗng để Controller trả 404.
3. Nếu Milvus khả dụng, lấy vector và tìm `max(limit * 4, 24)` ứng viên. Lấy nhiều hơn số cần hiển thị vì còn phải loại bản thân, trùng và dữ liệu không phù hợp.
4. Nạp ứng viên theo ID từ MariaDB, loại sản phẩm không còn active và xử lý thứ tự ưu tiên.
5. Trả DTO chứa thông tin cần hiển thị, không trả toàn bộ entity/quan hệ JPA.

### 6.3. Thứ tự chọn kết quả thực tế

`assembleRecommendationResponse()` thực hiện:

1. Cho sản phẩm mốc vào tập `seenIds` để không tự gợi ý lại nó.
2. Ưu tiên ứng viên Milvus có cùng `kind` với sản phẩm mốc.
3. Nếu còn thiếu, bổ sung sản phẩm cùng loại từ MariaDB.
4. Chỉ sau đó mới xét ứng viên Milvus khác loại.
5. Nếu vẫn thiếu, cho phép fallback khác loại từ MariaDB.

Ví dụ: đang xem điện thoại thì một điện thoại fallback có thể được ưu tiên trước một phụ kiện Milvus. Đây là lựa chọn nghiệp vụ để kết quả phù hợp loại sản phẩm, không chỉ xếp theo điểm vector thuần túy.

Fallback MariaDB xếp theo mức ưu tiên: cùng loại + danh mục + hãng; cùng loại + danh mục; cùng loại + hãng; cùng loại; sau cùng khác loại. Trong cùng mức, xét chênh lệch giá tuyệt đối rồi ID.

Code chỉ bắt buộc sản phẩm đang bán, không bắt buộc mọi gợi ý đều còn tồn. DTO có `inStock` để giao diện biểu diễn tình trạng. Không được nói tất cả sản phẩm đề xuất đều mua được ngay.

### 6.4. Hiểu response

```json
{
  "productId": 10,
  "source": "fallback",
  "recommendations": [
    {
      "id": 11,
      "name": "Sản phẩm minh họa",
      "brand": "Hãng A",
      "kind": "PHONE",
      "price": 10000000,
      "originalPrice": 11000000,
      "image": "/images/products/example.webp",
      "chipset": "Chip minh họa",
      "inStock": true
    }
  ]
}
```

Đây là JSON minh họa, không phải kết quả đã đo trên máy. `source="milvus"` nghĩa là có dùng ít nhất một ứng viên Milvus trong danh sách được chọn; các vị trí còn lại vẫn có thể là fallback. `source="fallback"` không có nghĩa website gặp lỗi hoặc AI đang tạo câu trả lời.

### 6.5. Tại sao vẫn đọc MariaDB sau khi có ID từ Milvus

Milvus là index tìm kiếm phụ, có thể chậm đồng bộ so với dữ liệu chính. MariaDB cung cấp tên, giá, ảnh, trạng thái và tồn kho để dựng DTO. Việc kiểm tra lại giúp loại ID đã ngừng bán và tránh lấy index vector làm nguồn quyết định nghiệp vụ giao dịch.

Code dùng `TransactionTemplate` cho các khối đọc, với `PROPAGATION_SUPPORTS` và read-only. Ý đồ là tách việc đọc dữ liệu khỏi gọi mạng dài; SUPPORTS có thể tham gia transaction bên ngoài nếu có, không có nghĩa luôn mở một transaction mới hoặc bảo đảm không giữ kết nối trong mọi cách gọi.

### 6.6. Milvus lỗi thì xử lý ra sao

Khi thao tác Milvus lỗi, `VectorStoreService` bỏ trạng thái ready và ghi thời điểm lỗi. Mặc định có cooldown 30 giây: trong thời gian này không thử lại liên tục. Sau cooldown, một lần kiểm tra khả dụng có thể khởi tạo lại; đây không phải cam kết chắc chắn phục hồi sau đúng 30 giây.

Lần gặp lỗi ban đầu vẫn có thể phải chờ timeout/RPC deadline. Circuit breaker đơn giản này giảm việc lặp lại chờ mạng, không biến mọi request thành không có độ trễ.

### 6.7. Cách trình bày trong khoảng một phút

> Khi mở sản phẩm, hệ thống lấy sản phẩm đó làm mốc. Nếu Milvus sẵn sàng, service lấy hoặc tạo embedding, tìm các vector gần nhau rồi nhận ID ứng viên. Sau đó service đọc lại MariaDB, loại bản thân và dữ liệu không còn bán, ưu tiên cùng loại và bổ sung fallback theo danh mục, hãng, giá. Kết quả trả qua DTO cho giao diện. MongoDB dùng làm cache embedding, còn Milvus dùng tìm vector. Nếu Milvus tắt hoặc lỗi, hệ thống vẫn có phương án gợi ý từ MariaDB.

## 7. AI và quy trình chatbot

### 7.1. Hệ thống tự làm gì và thuê mô hình làm gì

Ứng dụng tự làm giao diện, kiểm tra input, truy xuất sản phẩm, chuẩn bị prompt, lưu lịch sử, hậu xử lý ID và tạo thẻ sản phẩm. Mô hình bên ngoài nhận messages rồi sinh phần văn bản trả lời. Nhóm không viết từ đầu hoặc huấn luyện LLM trong repository này.

Các thành phần chính: [chatbot.js](../src/main/resources/static/js/chatbot.js), [AiProductController](../src/main/java/iuh/fit/www_phone_ver1/controller/api/AiProductController.java), [ChatbotService](../src/main/java/iuh/fit/www_phone_ver1/service/ai/ChatbotService.java), [OpenAiCompatibleChatModel](../src/main/java/iuh/fit/www_phone_ver1/service/ai/OpenAiCompatibleChatModel.java), [JdbcChatMemory](../src/main/java/iuh/fit/www_phone_ver1/service/ai/JdbcChatMemory.java).

### 7.2. Bước 1: khách gửi câu hỏi

`chatbot.js` lấy nội dung, bỏ khoảng trắng hai đầu và không gửi chuỗi rỗng. Script thêm bong bóng người dùng, khóa nút gửi trong lúc đợi, hiện hiệu ứng đang trả lời rồi gửi:

```http
POST /api/ai/chat
Content-Type: application/json
```

```json
{"message": "Em muốn tìm điện thoại chơi game khoảng 10 triệu"}
```

Request chỉ gửi message; client không tự chọn `conversationId` trong JSON. Cookie cùng nguồn được gửi kèm để server xác định cuộc hội thoại.

### 7.3. Bước 2: Controller kiểm tra và xác định hội thoại

`AiProductController.chat()` thực hiện:

1. Kiểm tra rate limit: tối đa 20 yêu cầu trong cửa sổ 60 giây theo bucket hiện tại, dùng chung cơ chế với API so sánh AI.
2. Từ chối message rỗng hoặc dài hơn 500 ký tự với HTTP 400; vượt giới hạn gọi thì HTTP 429.
3. Bảo đảm có HttpSession, sau đó lấy hoặc tạo `ptv_sid` làm conversation ID.
4. Gọi `chatbotService.chat(trimmed, conversationId)` và trả `ChatResponseDTO`.
5. Trong `finally`, ghi `CHAT_MESSAGE` với `durationMs` và `ChatTopic` phân loại bằng từ khóa.

Bucket rate limit nằm trong RAM, khóa theo IP hoặc IP kết hợp HTTP session nếu đã có. Đây không phải giới hạn phân tán theo tài khoản trên toàn hệ thống nhiều server. Việc kiểm tra bucket xảy ra trước bước tạo session mới, nên không nên diễn giải thành giới hạn tuyệt đối 20 câu cho một người thật.

### 7.4. Bước 3: lấy lịch sử từ MariaDB

`ChatbotService.chat()` yêu cầu conversation ID hợp lệ rồi gọi `chatMemory.get(sessionId, 20)`. Bean thực thi `ChatMemory` là `JdbcChatMemory`.

Bảng `chat_memory_messages` có `conversation_id`, `message_type`, `message_text`, thời điểm và ID. Mỗi lần trả lời, service ghi cả message user và assistant. Sau khi thêm, code xóa các message cũ để giữ tối đa 20 message cho conversation đó.

**20 message không phải 20 lượt hỏi đáp:** một cặp hỏi và trả lời là hai message, nên thông thường khoảng 10 cặp được giữ lại. Query lấy ID giảm dần để chọn phần mới nhất rồi đảo lại để đưa vào prompt theo thứ tự thời gian. Không có bước tự tóm tắt toàn bộ hội thoại cũ.

Lịch sử nằm ở MariaDB chứ không phải MongoDB hay Milvus. Cookie bị xóa/đổi thì ID mới không tự gắn lại lịch sử cũ chỉ vì đăng nhập cùng tài khoản. Chức năng này là bộ nhớ theo visitor ID, chưa phải đồng bộ hội thoại đa thiết bị theo userId.

### 7.5. Bước 4: chuẩn bị dữ liệu sản phẩm và chính sách

Nếu có model và key được service coi là hợp lệ, `buildProductContext()` lấy trang đầu tối đa 60 sản phẩm đang bán từ MariaDB. `prioritizeContextProducts()` so các token từ câu hỏi với tên, hãng, tag nhu cầu và loại sản phẩm để ưu tiên tối đa 25 sản phẩm đưa vào prompt.

Thông tin mỗi sản phẩm gồm ID, tên, hãng, giá, chip, camera, pin và bảo hành. Đây là chọn theo từ khóa trong tập dữ liệu được lấy, không phải tìm top 25 bằng Milvus hoặc tìm trên toàn catalog không giới hạn.

Service đọc thêm tệp [chatbot-knowledge.txt](../src/main/resources/prompts/chatbot-knowledge.txt), tối đa 16.384 byte, làm thông tin chính sách. Tệp này mô tả bảo hành, đổi trả, giao hàng, thanh toán, phụ kiện và tư vấn trả góp. Nội dung tệp cần được cập nhật khi chính sách thay đổi; nó không tự lấy mọi cấu hình nghiệp vụ hiện hành từ database.

### 7.6. Bước 5: tạo prompt

[chatbot-system.st](../src/main/resources/prompts/chatbot-system.st) là khuôn system prompt. Code thay `{productContext}` và `{knowledgeContext}` bằng dữ liệu đã chuẩn bị, sau đó tạo danh sách:

```text
1. SystemMessage: vai trò tư vấn + dữ liệu sản phẩm + chính sách + quy tắc trả lời
2. Các UserMessage/AssistantMessage gần nhất của cùng conversation
3. UserMessage mới
```

Ví dụ diễn giải, không phải toàn bộ prompt thực:

```text
system: Em là trợ lý tư vấn của PTV Mobile.
        Đây là những sản phẩm đang bán và chính sách được cung cấp.
        Khi gợi ý sản phẩm, thêm mã [SUGGEST:ID].
user: Tôi cần máy chơi game.
assistant: Anh/chị dự kiến ngân sách bao nhiêu?
user: Khoảng 10 triệu, ưu tiên pin tốt.
```

Prompt định hướng mô hình dùng dữ liệu cửa hàng và mã sản phẩm, nhưng không bảo đảm mô hình luôn đúng. Giá trong ngữ cảnh chủ yếu là giá ở cấp Product, chưa phải báo giá cuối cho một biến thể kèm toàn bộ ưu đãi. Giá chính thức cần kiểm tra lại ở trang sản phẩm và checkout.

Đây là bổ sung ngữ cảnh từ database và tệp tri thức. Không có bước embed câu hỏi rồi tìm chunk chính sách trên Milvus trong `ChatbotService`; không nên giới thiệu thành chatbot RAG dùng vector database đã hoàn chỉnh.

### 7.7. Bước 6: gọi mô hình bằng client tự viết

`OpenAiCompatibleChatModel` là `@Component`, `@Primary` và implement `ChatModel` của Spring AI. Dự án sử dụng các kiểu `Prompt`, `Message`, `ChatMemory`, nhưng lớp này tự chuyển chúng thành HTTP request bằng `RestClient`.

```text
Prompt Java
→ messages có role system/user/assistant
→ JSON gồm model, messages, temperature, max_tokens
→ POST {baseUrl}/chat/completions, key nằm ở server
→ đọc choices[0].message.content
→ chuyển thành ChatResponse của Spring AI
```

Client nhận diện key bắt đầu `gsk_` để chọn mặc định Groq; các key khác dùng nhánh OpenAI. Code còn xét base URL và model tùy chỉnh để tránh một số trường hợp ghép sai endpoint/model. Đây là logic của dự án, không phải bảo đảm mọi key hay mọi model đều được nhà cung cấp hỗ trợ.

Timeout kết nối đặt 5 giây, đọc phản hồi 15 giây. Lỗi HTTP, DNS, kết nối hoặc timeout được log và ném ngoại lệ; service phía trên sẽ xử lý fallback ở nhánh gọi model.

`stream()` của client ném `UnsupportedOperationException`. Giao diện hiện hiệu ứng đang gõ nhưng đợi JSON hoàn chỉnh, chưa phải streaming từng token bằng SSE/WebSocket.

### 7.8. Bước 7: hậu xử lý câu trả lời và dựng thẻ

Mô hình được yêu cầu chèn marker dạng `[SUGGEST:10]`. Service:

1. Dùng regex lấy ID và bỏ trùng.
2. Tìm bổ sung tên sản phẩm xuất hiện trong câu trả lời; nếu chưa có ID, dùng thứ tự ưu tiên theo câu hỏi để lấy một số sản phẩm.
3. Giới hạn danh sách gợi ý tối đa bốn sản phẩm.
4. Bỏ marker khỏi văn bản để người dùng không phải đọc mã nội bộ.
5. Đọc lại MariaDB theo ID và chỉ dựng product card cho sản phẩm đang bán.
6. Lưu cặp user/assistant và trả DTO.

Method `completeSuggestedProductIds()` còn bổ sung từ tên trong câu trả lời khi đã có ID; hàm được đổi tên từ `autoMatchProductsIfEmpty()` trong commit `a16f71a` để mô tả đúng hành vi này. Không được xem mọi ID mô hình đưa ra là đáng tin. `productCards` được kiểm tra lại theo database; danh sách `suggestedProducts` vẫn có thể chứa ID mà cuối cùng không tạo được card.

DTO trả gồm `reply`, `suggestedProducts` và `productCards`. Giá/ảnh trên card được lấy từ dữ liệu ứng dụng, không lấy nguyên một đường dẫn mua hàng do LLM tự tạo. Frontend dùng text/DOM để dựng card; phần định dạng lời chat có bước escape HTML trước khi thêm định dạng giới hạn. Những biện pháp này không bảo đảm nội dung tư vấn hoàn toàn chính xác.

### 7.9. Bước 8: khi AI không sẵn sàng

Service dùng fallback nếu thiếu key/model, key là placeholder/demo, model gọi lỗi hoặc trả nội dung rỗng. Fallback kiểm tra vài từ khóa để đưa câu trả lời mẫu, hướng dẫn khách dùng danh sách sản phẩm hoặc chức năng so sánh; nó trả danh sách thẻ rỗng.

Fallback cũng được lưu vào chat memory. Nó không tự tư vấn thông minh như LLM và hiện không dùng lịch sử để suy luận câu trả lời theo các lượt trước.

Việc lấy lịch sử và lưu lịch sử vẫn phụ thuộc MariaDB. Một lỗi database ở các bước này không mặc nhiên được nhánh bắt lỗi model xử lý. Vì vậy, chỉ nên nói có fallback khi AI không khả dụng, không khẳng định chatbot luôn chạy khi mọi dịch vụ đều lỗi.

### 7.10. Luồng chatbot đầy đủ

```mermaid
sequenceDiagram
    participant U as Giao diện chat
    participant C as AiProductController
    participant S as ChatbotService
    participant DB as MariaDB
    participant L as Mô hình bên ngoài
    participant T as TrackingService
    U->>C: Message và cookie cùng nguồn
    C->>C: Rate limit, validation, conversation ID
    C->>S: chat(message, conversationId)
    S->>DB: Lấy tối đa 20 message
    alt Có cấu hình AI phù hợp
        S->>DB: Lấy sản phẩm, ưu tiên theo từ khóa
        S->>S: Ghép chính sách và system prompt
        S->>L: POST chat/completions
        L-->>S: Văn bản trả lời hoặc lỗi
        S->>DB: Kiểm tra ID để dựng product card
    else Không có AI hoặc gọi model thất bại
        S->>S: Tạo câu trả lời fallback
    end
    S->>DB: Lưu cặp hỏi đáp, giữ tối đa 20 message
    S-->>C: ChatResponseDTO
    C->>T: Ghi durationMs và chủ đề trong finally
    C-->>U: JSON cho lời chat và thẻ sản phẩm
```

Nhánh gọi model lỗi cũng chuyển sang fallback trong code; sơ đồ gom trường hợp để dễ trình bày. Các lỗi validation/rate limit xảy ra trước nhánh này không được hiểu là đã tạo một lượt chat thành công.

## 8. AI mô tả và so sánh sản phẩm

### 8.1. Các endpoint

| Endpoint | Luồng thực tế |
| --- | --- |
| `GET /api/ai/description/{productId}` | Kiểm tra sản phẩm active, lấy/sinh mô tả và điểm nổi bật; không thấy gọi limiter trong method này. |
| `POST /api/ai/description/{productId}/refresh` | ADMIN + CSRF; xóa cache và tạo lại mô tả, điểm nổi bật. |
| `GET /api/ai/compare?a=...&b=...` | Có rate limit, kiểm tra hai sản phẩm active, dùng AI hoặc so sánh mẫu. |
| `POST /api/ai/chat` | Luồng hội thoại đã giải thích ở phần 7. |

Chat và compare dùng cùng cấu trúc bucket rate limit. Không nên nói mọi endpoint AI đều được giới hạn giống nhau chỉ vì comment hoặc tài liệu API có ghi như vậy.

### 8.2. Mô tả và điểm nổi bật

[ProductDescriptionService](../src/main/java/iuh/fit/www_phone_ver1/service/ai/ProductDescriptionService.java) có hai `ConcurrentMapCache` trong RAM: một cho description, một cho features, khóa theo productId.

Lần đầu, nếu AI được service coi là sẵn sàng, dữ liệu Product được đưa vào [product-description.st](../src/main/resources/prompts/product-description.st) và [product-features.st](../src/main/resources/prompts/product-features.st). Service gọi model cho hai công việc riêng. Features được tách theo dòng, bỏ ký tự đầu dòng và giới hạn tối đa năm mục.

Các lần sau có cache thì dùng lại. Trong lớp này không thấy TTL hoặc giới hạn số phần tử; không được nhầm cache này với MongoDB cache vector hoặc khẳng định nó dùng Caffeine chỉ vì dự án có dependency Caffeine. Khởi động lại làm mất cache RAM.

Nếu AI không sẵn sàng, code ghép mô tả/điểm nổi bật theo mẫu từ dữ liệu sản phẩm. Khi thiếu thông số, features fallback còn có những câu quảng bá chung. Những câu này không phải kết quả benchmark, không nên dùng để khẳng định hiệu năng hoặc camera của máy đã được kiểm chứng.

Fallback có thể được cache như kết quả bình thường. Nếu điều kiện dịch vụ thay đổi, cần cơ chế refresh/clear phù hợp để lấy nội dung mới. Listener catalog có xóa cache ở những đường phát event; sửa SQL trực tiếp hoặc nhánh không phát event không tự bảo đảm cache được làm mới.

### 8.3. So sánh bằng AI khác so sánh thông số

`ProductDescriptionService.compareProducts()` ghép dữ liệu hai Product vào [product-compare.st](../src/main/resources/prompts/product-compare.st), gọi model và trả văn bản. Nếu lỗi thì trả đoạn so sánh chung theo mẫu.

Chức năng này khác giao diện so sánh các thông số ở `/compare`. Bảng thông số có thể dùng dữ liệu có cấu trúc mà không cần LLM; văn bản AI là phần diễn giải bổ sung.

Controller có thể trả HTTP 200 cả khi đang sử dụng nội dung fallback. HTTP 200 cho biết request đã được xử lý theo thiết kế, không chứng minh nhà cung cấp AI đã trả lời thành công.

## 9. Mối liên hệ và các trường hợp lỗi

### 9.1. Một hành trình kết nối ba module

1. Khách tìm “điện thoại chơi game”: JavaScript phát SEARCH.
2. Khách mở một sản phẩm: có thể có PRODUCT_CLICK và PAGE_VIEW từ hai thời điểm khác nhau.
3. Vùng sản phẩm tương tự gọi recommendation: lấy vector sản phẩm mốc, tìm Milvus nếu có, rồi kiểm tra/bổ sung MariaDB.
4. Khách hỏi chatbot: lấy lịch sử MariaDB, sản phẩm theo từ khóa và tệp chính sách; gọi model nếu sẵn sàng.
5. Controller ghi CHAT_MESSAGE với thời lượng và chủ đề; `ChatTopic.classify()` là quy tắc keyword theo thứ tự enum, không phải một mô hình phân loại được huấn luyện.
6. Worker lưu tracking vào MongoDB; job tổng hợp cập nhật dashboard sau đó.
7. Khi quay lại trang chủ, quy tắc quan tâm và luồng gợi ý theo sản phẩm vừa xem có thể thay đổi nội dung hiển thị.

Không có bước tự cập nhật trọng số LLM từ hành trình này. Cũng không thấy một vector hồ sơ khách hàng được lưu và so sánh trong Milvus ở luồng recommendation hiện tại.

### 9.2. Ma trận lỗi và kết quả có thể thấy

| Tình huống | Hành vi có trong code | Giới hạn cần nói rõ |
| --- | --- | --- |
| MongoDB không kết nối được | Worker bắt lỗi ghi event; embedding có thể tính lại; home interest có nhánh DEFAULT. | Có thể mất sự kiện, chờ timeout; dashboard có truy vấn không được bao toàn bộ bằng fallback. |
| Milvus tắt hoặc lỗi | Recommendation dùng MariaDB; có cooldown khi gọi Milvus lỗi. | Lần lỗi đầu vẫn có thể chậm; cần phân biệt cấu hình với khả dụng. |
| Remote embedding lỗi khi đang dùng provider OpenAI | Có thể sinh vector local ở lớp embedding nhưng recommendation từ chối trộn provider. | Không tự ghi local vector vào index OpenAI để giả như mọi thứ vẫn đồng nhất. |
| Chat model thiếu key/lỗi/rỗng | Service trả lời mẫu và lưu lịch sử nếu database hoạt động. | Không có chất lượng suy luận như model; lỗi memory/database có thể vẫn làm request thất bại. |
| Tracking executor đầy | Service bắt TaskRejectedException. | Controller tracking vẫn có thể trả 204 và event bị bỏ. |
| Tắt JavaScript | Không có phần lớn event client hoặc chat/carousel động. | Interceptor vẫn có thể ghi GET trong phạm vi đã cấu hình. |
| MariaDB lỗi | Sản phẩm, nghiệp vụ và lịch sử chat bị ảnh hưởng. | MongoDB/Milvus không tự thay thế nguồn dữ liệu giao dịch chính. |

### 9.3. Những điều không nên khẳng định khi bảo vệ

- “Có carousel nên chắc chắn Milvus đang chạy.” Carousel có thể đang hiển thị fallback.
- “Có lời trả lời nên chắc chắn LLM đang chạy.” Service có nội dung mẫu.
- “Có 204 nên event đã lưu.” Lưu tracking là bất đồng bộ và có thể thất bại.
- “PURCHASE là đã trả tiền.” Event được ghi sau tạo đơn theo từng dòng hàng.
- “Dashboard conversion là tỷ lệ mua hàng.” Code hiện dùng thêm giỏ chia click.
- “Khách mới là người mới.” Chỉ là định danh cookie có lần xem đầu trong dữ liệu.
- “Đã băm IP thì hoàn toàn ẩn danh.” Vẫn có nhiều trường liên kết người dùng và hành vi.
- “Reindex là train lại AI.” Đây là đồng bộ dữ liệu tìm kiếm.
- “Chatbot hỏi Milvus rồi trả lời.” Code hiện lấy ngữ cảnh sản phẩm bằng repository và từ khóa.
- “Mọi gợi ý đều còn hàng hoặc mọi giá tư vấn là giá chốt.” DTO có tình trạng tồn; checkout mới kiểm tra giao dịch thực tế.

### 9.4. Các điểm có thể đề xuất cải thiện

Đây là hướng cải thiện, chưa phải tính năng đã hiện thực: queue bền vững và chống trùng tracking; định nghĩa rõ các chỉ số theo paid/delivered; kiểm soát dữ liệu đầu vào tracking chặt hơn; chính sách lưu/xóa dữ liệu; giới hạn và TTL cho cache; rate limit dùng chung giữa nhiều instance; đồng bộ vector qua outbox/retry; tách collection theo model hoặc lập kế hoạch rebuild khi đổi model; retrieval chính sách có trích dẫn nếu phát triển RAG; đánh giá chất lượng gợi ý bằng dữ liệu có nhãn.

API tracking công khai hiện chấp nhận cả các tên sự kiện nằm trong allowlist do client gửi, không có bằng chứng giao dịch kèm theo và chưa xác thực chặt mọi productId/keyword/giá trị metadata. Vì vậy, dữ liệu này có thể thiếu, trùng hoặc bị gửi giả; số liệu tài chính và quyết định thanh toán phải dựa trên nghiệp vụ phía server và database chính.

## 10. Cấu hình và cách demo

### 10.1. Những cấu hình cần biết

Các giá trị dưới đây là tên cấu hình và mặc định trong source, không phải thông tin xác thực thật. Profile và biến môi trường có thể ghi đè chúng.

| Cấu hình | Tác dụng |
| --- | --- |
| `spring.mongodb.uri` / `MONGODB_URI` | Kết nối MongoDB; các profile chính lấy URI từ biến môi trường. |
| `app.milvus.enabled` / `MILVUS_ENABLED` | Quyết định tạo client Milvus. |
| `app.milvus.host`, `app.milvus.port` | Mặc định `localhost`, `19530` ở cấu hình cơ sở; trong Docker thường dùng tên service. |
| `app.milvus.collection`, `app.milvus.dimension` | Mặc định `product_embeddings`, `1536`. |
| `app.milvus.retry-cooldown-ms` | Mặc định 30.000 ms khi constructor không có giá trị ghi đè. |
| `RECOMMENDATION_REINDEX_ENABLED` | Bật job định kỳ; không phải điều kiện duy nhất để gọi API reindex. |
| `RECOMMENDATION_INDEX_ON_STARTUP` | Bật warmup khi job đã được tạo. |
| `spring.ai.openai.api-key` / `OPENAI_API_KEY` | Key dùng bởi chat model tự viết và kiểm tra khả dụng ở AI service. |
| `spring.ai.openai.base-url`, `spring.ai.openai.chat.options.model` | Endpoint và model chat; cấu hình cơ sở hiện hướng tới Groq/OpenAI compatible. |
| `app.ai.embedding.api-key` | Lấy `OPENAI_EMBEDDING_API_KEY`, nếu không có thì lấy `OPENAI_API_KEY`, sau cùng placeholder. |
| `app.ai.embedding.base-url`, `app.ai.embedding.model` | Mặc định endpoint OpenAI và `text-embedding-3-small`, tách với cấu hình chat. |
| `CHATBOT_KNOWLEDGE` | Resource chính sách, mặc định tệp trong `prompts`. |
| `TRACKING_DAILY_STATS_INTERVAL_MS` | Chu kỳ tổng hợp, mặc định 60.000 ms. |
| `INVENTORY_ALERT_EMAIL` | Địa chỉ nhận cảnh báo tồn kho; để trống thì job không gửi. |

**Điểm quan trọng về OPENAI_ENABLED:** một số profile có `spring.ai.openai.chat.enabled`, nhưng `ChatbotService.isAiEnabled()`, `ProductDescriptionService.isAiEnabled()` và client tự viết hiện chủ yếu xét model/key. Không nên cho rằng chỉ đặt `OPENAI_ENABLED=false` sẽ chắc chắn ngăn mọi lời gọi AI nếu vẫn có key hợp lệ. Khi cần chế độ không gọi ngoài, phải đối chiếu đúng điều kiện trong code và cấu hình hiệu lực; placeholder được các service nhận diện là không dùng model.

Key Groq bắt đầu `gsk_` có thể dùng cho chat theo client hiện tại, nhưng `EmbeddingService` chủ động loại dạng key này khỏi nhánh remote embedding. Vì vậy, chat gọi được Groq không có nghĩa embedding đang gọi OpenAI. Có thể dùng key embedding riêng hoặc sử dụng local vector.

### 10.2. Phân biệt địa chỉ khi chạy local và Docker

Nếu Spring Boot chạy trên Windows còn MongoDB/Milvus chạy trong Docker với cổng được publish, host thường là `localhost`. Nếu Spring Boot chạy trong cùng Compose network, host thường là `mongodb` và `milvus`.

Các tên service Docker không tự phân giải như tên máy trên Windows. Một `.env` dùng cho container có thể không dùng nguyên xi cho Spring Boot chạy ngoài container. Docker daemon cũng phải hoạt động thì các container mới có thể khởi chạy.

Tài liệu này không yêu cầu xóa volume hoặc reset dữ liệu để demo. Chỉ cần kiểm tra đúng môi trường và cấu hình, tránh dùng số liệu seed như thể đó là hành vi khách thật. Dự án có `DashboardDemoData` dành cho profile `demo & dashboard-data`; dữ liệu preview của profile này là dữ liệu minh họa.

### 10.3. Kịch bản demo tracking

1. Mở Developer Tools của trình duyệt, xem Application/Cookies và tìm `ptv_sid`. Vì HttpOnly, không dùng `document.cookie` để kết luận cookie này không tồn tại.
2. Mở trang danh sách, click sản phẩm, gửi một từ khóa và thử thêm giỏ với số lượng hợp lệ.
3. Ở Network, tìm `POST /api/tracking`, mở request body để chỉ ra `eventType`, `productId`, `keyword`, `pageUrl`.
4. Lượt xem từ interceptor không nhất thiết có một request `POST /api/tracking` riêng ở Network; nó được tạo ngay trong request GET sản phẩm.
5. Dùng MongoDB client hoặc mongosh để kiểm tra bản ghi, đối chiếu đúng visitor ID và thời gian.

```javascript
// Chạy trong mongosh, dùng database phù hợp môi trường của bạn.
use ptv_mobile
db.user_events.find(
  { sessionId: "THAY_BANG_UUID_TRONG_COOKIE" },
  { eventType: 1, productId: 1, pageUrl: 1, keyword: 1, createdAt: 1, userId: 1 }
).sort({ createdAt: -1 }).limit(10)
```

Mở `/admin/analytics` bằng tài khoản quản trị và đợi chu kỳ summary nếu muốn đối chiếu biểu đồ. Giải thích được vì sao không thấy số mới ngay sau một click. Không xem 204 là kết quả kiểm tra cuối; phải đối chiếu bản ghi thực tế.

### 10.4. Kịch bản demo recommendation

Lấy ID của một sản phẩm đang bán từ URL, không mặc định ID 10 luôn tồn tại. Ví dụ PowerShell sau chỉ dùng ID minh họa:

```powershell
$productIdForDemo = 10
$recommendationResponse = Invoke-RestMethod -Uri "http://localhost:8080/api/recommendations/$productIdForDemo`?limit=6"
$recommendationResponse | ConvertTo-Json -Depth 6
```

Quan sát `productId`, `source`, số phần tử, loại, giá và `inStock`. Kiểm tra sản phẩm mốc không xuất hiện lại trong danh sách. Khi `source=fallback`, trình bày đúng là gợi ý từ MariaDB, không gọi đó là kết quả Milvus.

Để demo Milvus thực, cần client khả dụng, collection đúng dimension và có các vector tương thích. API reindex làm thay đổi index/cache, nên chỉ thực hiện trên môi trường demo đã chuẩn bị. Có thể dùng Console của chính trang ứng dụng sau khi đăng nhập ADMIN:

```javascript
// Đổi ctx nếu ứng dụng có context path, ví dụ /phone.
const ctx = '';
const tokenResponse = await fetch(ctx + '/api/csrf', { credentials: 'same-origin' });
if (!tokenResponse.ok) throw new Error('Cần đăng nhập trước khi lấy CSRF');
const csrf = await tokenResponse.json();
const indexResponse = await fetch(ctx + '/api/recommendations/reindex', {
  method: 'POST',
  credentials: 'same-origin',
  headers: { [csrf.headerName]: csrf.token }
});
console.log(indexResponse.status, await indexResponse.json());
```

Đọc summary và log collection ready, rồi gọi lại recommendation. Việc API reindex trả 200 không đồng nghĩa mọi phần tử đều thành công; cần đọc `failed`, `indexed` và `milvusAvailable`. Không đưa token/key thật vào ảnh báo cáo hoặc file hướng dẫn.

Muốn minh họa fallback, dùng một cấu hình demo riêng với Milvus tắt hoặc mô phỏng bằng test. Không cần dừng dịch vụ của môi trường đang được người khác sử dụng để chứng minh tính năng này.

### 10.5. Kịch bản demo chatbot và memory

1. Trong cùng trình duyệt, hỏi “Tôi cần máy chơi game”, sau đó “Ngân sách khoảng 10 triệu”.
2. Xem Network của `POST /api/ai/chat`: request chỉ có message; response có reply và các trường sản phẩm.
3. Nếu đang dùng model thật, mở code để giải thích system prompt, sản phẩm được chọn và lịch sử đã gửi. Nếu fallback, nói rõ đây là nội dung mẫu; không dùng nó để chứng minh model hiểu hội thoại.
4. Đối chiếu visitor ID trong cookie với `conversation_id` ở MariaDB.
5. Mở MongoDB để chỉ ra CHAT_MESSAGE chỉ ghi duration/chủ đề theo luồng này, trong khi nội dung chat đầy đủ được lưu ở MariaDB.

```sql
SELECT id, conversation_id, message_type, message_text, created_at
FROM chat_memory_messages
WHERE conversation_id = 'THAY_BANG_UUID_TRONG_COOKIE'
ORDER BY id DESC
LIMIT 20;
```

Khi minh họa trình duyệt ẩn danh có cookie khác, giải thích rằng hội thoại khác nhau theo ID; không khẳng định đây là cơ chế phân quyền chat hoàn chỉnh theo tài khoản.

### 10.6. Test nào chứng minh điều gì

| Test | Ý nghĩa để trình bày |
| --- | --- |
| `TrackingServiceTests` | Loại sự kiện, dữ liệu đã lọc, ngữ cảnh tài khoản và xử lý giao cho persistence. |
| `TrackingPersistenceServiceTests` | Gán userId cho người đăng nhập và ghi sự kiện cho khách vãng lai bằng repository thay thế. |
| `AnalyticsServiceTests` | Logic báo cáo/cảnh báo theo dữ liệu test. |
| `VectorStoreServiceTests` | Không có client, lỗi khởi tạo, cooldown, dimension sai, tạo collection/index và lỗi thao tác. |
| `RecommendationServiceTests` | Cache hit/miss, fallback MariaDB, không trộn provider, ưu tiên cùng loại và dọn ID cũ. |
| `RecommendationApiTests` | ID sai, sản phẩm không có, response DTO, quyền ADMIN và CSRF cho reindex. |
| `AiModuleUnitTests` | Mô tả/so sánh fallback, cache, câu trả lời fallback và loại card sản phẩm không active. |
| `JdbcChatMemoryTests` | Lưu theo conversation, đúng thứ tự, xóa đúng conversation và giữ 20 message. |

Ví dụ chạy một nhóm unit test, từ thư mục gốc:

```powershell
.\mvnw.cmd test '-Dtest=TrackingServiceTests,TrackingPersistenceServiceTests,AnalyticsServiceTests,VectorStoreServiceTests,RecommendationServiceTests,AiModuleUnitTests,JdbcChatMemoryTests'
```

Nếu wrapper gặp lỗi riêng của máy và đã có Maven, có thể dùng `mvn.cmd` với cùng tham số. Đây là hướng dẫn chạy, không phải bản ghi rằng các test vừa được chạy trong lúc tạo tài liệu. Test dùng mock hoặc HTTP local không chứng minh Milvus hay nhà cung cấp AI thật đang hoạt động; cần tách bằng chứng logic với bằng chứng tích hợp.

## 11. Câu hỏi bảo vệ và cách giải thích

### Câu 1. Vì sao dùng nhiều database, một database có được không

Có thể xây dựng phiên bản đơn giản với ít hệ lưu trữ hơn. Trong đồ án, MariaDB xử lý giao dịch và quan hệ; MongoDB lưu event/cache có cấu trúc linh hoạt; Milvus phục vụ tìm tương đồng vector. Đổi lại, hệ thống phức tạp hơn về cấu hình, đồng bộ và vận hành. Không nên nói quy mô hiện tại bắt buộc cần ba database mới chạy được.

### Câu 2. MongoDB và Milvus đều có vector thì khác nhau ở đâu

MongoDB trong luồng này là cache embedding kèm hash/provider để tránh tạo lại; thao tác chính là tìm theo productId. Milvus tạo index và tìm gần nhau theo vector. Code không dùng MongoDB Vector Search thay cho Milvus.

### Câu 3. 1.536 chiều có ý nghĩa gì

Mỗi sản phẩm được biểu diễn bằng 1.536 số theo cấu hình hiện tại. Query vector và collection phải khớp dimension. Đây không phải 1.536 sản phẩm hoặc 1.536 thông số có nhãn rõ ràng. Đổi model/dimension cần xem lại schema và rebuild dữ liệu phù hợp.

### Câu 4. Tại sao dùng IP mà nói đến cosine

Code chuẩn hóa vector về độ dài 1. Khi đó tích vô hướng bằng cosine similarity. Nếu bỏ chuẩn hóa, IP còn phụ thuộc độ dài vector nên không thể giải thích tương đương trong mọi trường hợp.

### Câu 5. Vì sao không trộn embedding local với OpenAI

Cùng số chiều không bảo đảm cùng không gian biểu diễn. Các vị trí số được tạo bằng phương pháp khác nhau, nên tính độ gần giữa chúng có thể không còn ý nghĩa. Service kiểm tra provider và bỏ nhánh vector khi một lần gọi remote chỉ trả được local fallback.

### Câu 6. Reindex có huấn luyện AI không

Không. Reindex đọc dữ liệu hiện có, lấy hoặc tính embedding, upsert index và dọn dữ liệu cache cũ. Nó không cập nhật trọng số model chat hoặc huấn luyện một model từ lịch sử người dùng.

### Câu 7. Vì sao phải lấy nhiều ứng viên rồi mới chọn sáu

Vì danh sách Milvus còn có bản thân sản phẩm, ID lỗi thời hoặc sản phẩm khác loại. Service cần lọc, ưu tiên nghiệp vụ và bổ sung cho đủ số lượng phù hợp. Tìm nhiều ứng viên tạo khoảng trống cho các bước đó.

### Câu 8. Có chống mất tracking hoàn toàn không

Chưa. Async giảm việc chờ lưu nhưng queue ở RAM, có thể đầy, mất khi tiến trình lỗi hoặc ghi MongoDB thất bại. Hiện chưa có durable queue, retry bền vững và event ID chống trùng. Các sự kiện client cũng chưa phải bằng chứng giao dịch đáng tin cậy.

### Câu 9. Vì sao tách TrackingPersistenceService ra một bean

Để lời gọi từ TrackingService đi qua proxy của Spring cho `@Async` và executor riêng. Đồng thời tách phần kiểm tra/tạo event khỏi phần đọc user và ghi database. Email đang xác thực được lấy ở request thread rồi truyền sang, thay vì dựa vào SecurityContext có sẵn trên worker.

### Câu 10. Chatbot biết dữ liệu cửa hàng bằng cách nào

Ứng dụng truy vấn sản phẩm, đọc tệp chính sách và ghép vào system prompt, kèm các message gần nhất. Model không được cấp tài khoản database và không tự chạy SQL trong luồng này. Dữ liệu gửi tới nhà cung cấp gồm nội dung prompt và lịch sử được ứng dụng đưa vào, không phải tự động toàn bộ database.

### Câu 11. Đây đã là chatbot RAG dùng Milvus chưa

Chưa có luồng đó trong ChatbotService. Có truy xuất dữ liệu để bổ sung ngữ cảnh, nhưng phần chọn sản phẩm dựa trên repository và từ khóa, còn chính sách đọc từ tệp. Milvus hiện phục vụ recommendation theo sản phẩm. Nếu phát triển RAG vector, cần thêm chunking, embedding tài liệu/câu hỏi, retrieval và cơ chế dẫn nguồn phù hợp.

### Câu 12. Vì sao chatbot có thể nhớ câu trước

Vì service lấy message của cùng conversation ID trong MariaDB và gửi lại trong prompt. Không phải model được huấn luyện lại sau mỗi lượt. Code giữ tối đa 20 message, không phải bộ nhớ không giới hạn; fallback hiện chưa suy luận theo lịch sử.

### Câu 13. Làm sao hạn chế AI gợi ý sản phẩm không tồn tại

Prompt cung cấp sản phẩm và yêu cầu dùng ID; service trích ID, đối chiếu database và chỉ dựng card cho sản phẩm active. Tuy nhiên, lời văn vẫn có thể sai hoặc có ID không hợp lệ trong danh sách thô. Đây là các lớp hạn chế rủi ro, không phải bảo đảm model không bao giờ bịa.

### Câu 14. Dự báo hết hàng có thật sự là AI không

Phần hiện tại là công thức kết hợp lượng đặt và điều kiện tương tác, không có training và đánh giá một mô hình dự báo. ChatTopic và nhóm quan tâm trang chủ cũng dùng keyword/quy tắc. Cần phân biệt chúng với model ngôn ngữ bên ngoài.

### Câu 15. Dữ liệu giữa ba database có commit cùng nhau không

Không có distributed transaction chung. Dữ liệu chính được lưu ở MariaDB, một số công việc đồng bộ chạy sau commit và có reindex để hỗ trợ cập nhật lại. Có thể tồn tại khoảng trễ hoặc lỗi từng phần; vì thế vẫn phải kiểm tra dữ liệu hiện hành tại MariaDB trước khi trả thông tin gợi ý hoặc thực hiện giao dịch.

### Câu 16. Điểm yếu nào có thể tự chỉ ra trong phần mình làm

Có thể chỉ ra những điều thật đang có: tracking không bảo đảm giao nhận; API event chưa chống gửi giả/chống trùng; chỉ số conversion chưa phải tỷ lệ thanh toán; cache mô tả chưa có TTL trong lớp; chatbot chưa truy xuất vector; rate limit ở RAM; đồng bộ vector chưa có outbox bền vững. Trình bày kèm cách kiểm tra và đề xuất, không nói đã sửa nếu chưa sửa.

## 12. Bài trình bày mẫu

### 12.1. Mở đầu khoảng 30 giây

> Trong PTV Mobile, ba phần này có nhiệm vụ khác nhau. User tracking ghi nhận cách người dùng tương tác. Recommendation dùng dữ liệu sản phẩm và có thể dùng Milvus để tìm các sản phẩm tương tự. AI tạo nội dung tư vấn, mô tả và so sánh thông qua API mô hình bên ngoài. MariaDB vẫn là nguồn dữ liệu nghiệp vụ chính. Em sẽ trình bày lần lượt dữ liệu đầu vào, các bước xử lý và kết quả của từng phần.

### 12.2. Trình bày tracking khoảng một phút

> Khi khách click sản phẩm hoặc gửi từ khóa, JavaScript gửi một event về API tracking. Riêng lượt xem sản phẩm và sự kiện sau tạo đơn còn được ghi ở phía server. Hệ thống dùng cookie ptv_sid để liên kết hành vi trong cùng trình duyệt và bổ sung userId khi xác định được tài khoản đăng nhập. TrackingService kiểm tra loại event, lọc URL và metadata, băm IP rồi chuyển việc lưu sang trackingExecutor. Worker lưu vào user_events trong MongoDB. Một job tổng hợp theo ngày để dashboard đọc nhanh hơn. Dữ liệu còn được dùng cho quy tắc nhóm quan tâm trang chủ. Cơ chế này chưa bảo đảm mọi event đều được lưu; tỷ lệ conversion hiện là thêm giỏ chia click, không phải tỷ lệ đã thanh toán.

### 12.3. Trình bày vector khoảng một đến hai phút

> Mỗi sản phẩm được chuyển thành dữ liệu đặc trưng và một vector mặc định 1.536 chiều. Nếu có cấu hình embedding phù hợp, ứng dụng gọi API; nếu không, có thuật toán local dựa trên đặc trưng và trọng số. MongoDB giữ cache vector kèm hash và provider để biết khi nào cần tính lại. Milvus giữ index để tìm những vector gần nhau. Khi reindex, service đọc các sản phẩm đang bán, lấy hoặc tạo vector, kiểm tra sự tương thích rồi upsert theo productId. Khi khách xem một sản phẩm, service dùng sản phẩm đó làm mốc, tìm nhiều ứng viên, đọc lại MariaDB để loại dữ liệu không phù hợp và ưu tiên cùng loại. Nếu chưa đủ hoặc Milvus lỗi thì bổ sung bằng quy tắc danh mục, hãng và chênh lệch giá. Reindex là đồng bộ dữ liệu, không phải huấn luyện LLM; và source milvus có thể vẫn đi kèm một số kết quả fallback.

### 12.4. Trình bày AI khoảng một đến hai phút

> Khi khách gửi câu hỏi, Controller kiểm tra độ dài, rate limit và lấy conversation ID. Service đọc tối đa 20 message gần nhất từ MariaDB, chọn thông tin sản phẩm theo từ khóa và đọc tệp chính sách. Các dữ liệu này được ghép thành system prompt rồi gửi cùng lịch sử và câu hỏi mới đến model thông qua client OpenAI compatible tự viết. Khi nhận trả lời, service lấy các mã gợi ý, kiểm tra sản phẩm trong database, dựng card và lưu lại cặp hỏi đáp. Controller còn ghi thời gian và chủ đề sang tracking. Nếu không gọi được model thì có câu trả lời mẫu, nhưng chất lượng không tương đương model thật. Chatbot hiện chưa dùng Milvus để truy xuất chính sách; Milvus nằm trong luồng recommendation riêng. Ứng dụng có giới hạn lịch sử, dữ liệu ngữ cảnh và chưa streaming từng token.

### 12.5. Cách kết thúc và chuyển sang code

> Điểm em cần kiểm soát là mỗi phần có thể có dữ liệu trễ hoặc fallback, nên không chỉ nhìn giao diện để kết luận tích hợp thật đã hoạt động. Em kiểm tra request, dữ liệu lưu và các trường trạng thái, đồng thời có test cho nhánh lỗi, cache và dữ liệu không hợp lệ. Sau đây em mở method tương ứng để giải thích từng bước.

Nếu được hỏi bất ngờ một method, dùng năm câu: nhận gì, kiểm tra gì, gọi thành phần nào, thay đổi dữ liệu nào, và khi lỗi thì làm gì. Trả lời theo dữ liệu chạy qua code sẽ dễ nhớ hơn học thuộc một đoạn giới thiệu.

## 13. Bản đồ mã nguồn và bài tự luyện

### 13.1. Các điểm dừng khi mở code trước giảng viên

| Thứ tự | File | Điểm cần chỉ |
| --- | --- | --- |
| 1 | [tracking.js](../src/main/resources/static/js/tracking.js) | `trackEvent()`, listener, body JSON, keepalive. |
| 2 | [TrackingInterceptor](../src/main/java/iuh/fit/www_phone_ver1/interceptor/TrackingInterceptor.java) | Phạm vi GET được ghi và cách lấy productId từ đường dẫn. |
| 3 | [TrackingSession](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/TrackingSession.java) | Đọc/tạo UUID và cookie HttpOnly. |
| 4 | [TrackingController](../src/main/java/iuh/fit/www_phone_ver1/controller/api/TrackingController.java) | Nhận DTO, gọi service và trả 204. |
| 5 | [TrackingService](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/TrackingService.java) | Allowlist, safeMeta, safePageUrl, hashIp, capture tài khoản. |
| 6 | [TrackingPersistenceService](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/TrackingPersistenceService.java) | Async, gán userId, save và bắt lỗi. |
| 7 | [TrackingAsyncConfig](../src/main/java/iuh/fit/www_phone_ver1/config/TrackingAsyncConfig.java) | Pool tracking khác pool gửi mail. |
| 8 | [DailyTrackingStats](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/DailyTrackingStats.java) | Lịch tổng hợp, aggregation, dữ liệu summary. |
| 9 | [AnalyticsService](../src/main/java/iuh/fit/www_phone_ver1/service/tracking/AnalyticsService.java) | Công thức conversion, đơn hàng, forecast và nguồn câu hỏi chat. |
| 10 | [HomePersonalization](../src/main/java/iuh/fit/www_phone_ver1/service/catalog/HomePersonalization.java) | 30 event/30 ngày và quy tắc cộng điểm. |
| 11 | [RecommendationController](../src/main/java/iuh/fit/www_phone_ver1/controller/api/RecommendationController.java) | GET gợi ý, POST reindex và xử lý sai kiểu. |
| 12 | [RecommendationService](../src/main/java/iuh/fit/www_phone_ver1/service/vector/RecommendationService.java) | `recommend()`, `reindexAll()`, cache, listener và fallback. |
| 13 | [EmbeddingService](../src/main/java/iuh/fit/www_phone_ver1/service/ai/EmbeddingService.java) | toText, contentHash, local/remote và normalize. |
| 14 | [VectorStoreService](../src/main/java/iuh/fit/www_phone_ver1/service/vector/VectorStoreService.java) | Collection, IVF_FLAT, IP, upsert, search, cooldown. |
| 15 | [MilvusConfig](../src/main/java/iuh/fit/www_phone_ver1/config/MilvusConfig.java) và [VectorIndexJob](../src/main/java/iuh/fit/www_phone_ver1/config/VectorIndexJob.java) | Bean có điều kiện, startup và cron. |
| 16 | [AiProductController](../src/main/java/iuh/fit/www_phone_ver1/controller/api/AiProductController.java) | Validation, rate limit, conversation ID và finally tracking. |
| 17 | [ChatbotService](../src/main/java/iuh/fit/www_phone_ver1/service/ai/ChatbotService.java) | History, context, prompt, model, marker và fallback. |
| 18 | [OpenAiCompatibleChatModel](../src/main/java/iuh/fit/www_phone_ver1/service/ai/OpenAiCompatibleChatModel.java) | HTTP payload, endpoint, timeout và thiếu streaming. |
| 19 | [JdbcChatMemory](../src/main/java/iuh/fit/www_phone_ver1/service/ai/JdbcChatMemory.java) | Insert, lấy đúng thứ tự và xóa để giữ 20 message. |
| 20 | [ProductDescriptionService](../src/main/java/iuh/fit/www_phone_ver1/service/ai/ProductDescriptionService.java) | Hai cache RAM, prompt, refresh và các mẫu fallback. |
| 21 | [SecurityConfig](../src/main/java/iuh/fit/www_phone_ver1/config/SecurityConfig.java) | Public GET, ADMIN POST reindex/refresh và CSRF. |
| 22 | [application.properties](../src/main/resources/application.properties) và [pom.xml](../pom.xml) | Tên cấu hình, chat/embedding tách nhau và các dependency thật. |

### 13.2. Các bài tập khoảng 15–20 phút

1. Thêm một loại event mới: chỉ ra phải sửa allowlist, nơi phát sinh, cách lưu và nơi tổng hợp nào. Không chỉ thêm một chuỗi vào JavaScript rồi xem như xong.
2. Đổi giới hạn recommendation từ tối đa 12 thành một giá trị khác: tìm nơi clamp, DTO/API contract và test biên liên quan.
3. Thêm một trường vào product card chatbot: xác định DTO, bước lấy dữ liệu và phần render; không lấy trường quan trọng chỉ từ lời LLM.
4. Đổi chính sách giữ lịch sử: xác định cả số message lấy vào prompt và số message giữ trong database; giải thích vì sao sửa một chỗ có thể chưa đủ.
5. Viết test lỗi Milvus và chứng minh fallback cùng loại được ưu tiên; test bằng mock không được ghi vào báo cáo thành đã nghiệm thu cluster thật.
6. Sửa cách tính một chỉ số dashboard: định nghĩa rõ đơn vị, nguồn dữ liệu và trường hợp mẫu số 0 trước khi viết công thức.

### 13.3. Tự kiểm tra trước khi bảo vệ

- Tôi phân biệt được visitor ID, session đăng nhập và userId.
- Tôi chỉ được đường client và server tạo event, không nói mọi trang đều được ghi PAGE_VIEW.
- Tôi giải thích được vì sao 204 không bảo đảm ghi bền vững và PURCHASE chưa phải PAID.
- Tôi phân biệt được hash, vector, cache và vector index.
- Tôi mô tả được cả lập chỉ mục lẫn tìm kiếm, không gộp thành một bước.
- Tôi biết lúc nào dùng remote embedding, local vector hoặc fallback MariaDB.
- Tôi giải thích được không trộn provider và phải kiểm tra lại dữ liệu chính.
- Tôi chỉ được nơi tạo prompt, gọi HTTP model, lưu memory và hậu xử lý sản phẩm.
- Tôi nhớ giới hạn là 20 message, không phải 20 lượt hội thoại.
- Tôi không trình bày rule-based analytics thành mô hình AI đã train.
- Tôi nêu được chức năng đã có, nhánh fallback và giới hạn hiện tại bằng bằng chứng code.
- Tôi tự mở được ít nhất một test tracking, một test vector và một test AI để giải thích assertion.

### 13.4. Tài liệu tham khảo để đọc thêm

Nguồn quyết định hành vi của dự án là các file liên kết ở trên. Tài liệu nền tảng dùng để giải thích khái niệm:

- [Spring Framework — Task Execution and Scheduling](https://docs.spring.io/spring-framework/reference/integration/scheduling.html): executor, async và scheduler.
- [Milvus — IVF_FLAT](https://milvus.io/docs/ivf-flat.md): ý nghĩa index, nlist và nprobe. Ví dụ API trong tài liệu nền tảng có thể khác phiên bản SDK đang dùng; thông số thực của dự án lấy từ VectorStoreService.

Khi trình bày đóng góp hoặc việc sử dụng AI, đối chiếu nhật ký và Git thực tế. Một lỗi được phát hiện trong code không tự chứng minh lỗi đó do AI tạo ra hoặc nhóm đã sửa xong.
