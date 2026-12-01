# Hồ sơ thực hiện task giảng viên của Nguyễn Gia Vỉ

Ngày đối chiếu: 30/11/2026. MSSV: **23676951**. Nhánh thực hiện: **`refactor/vi-clean-code`**.

Tài liệu này ghi phần đã thực hiện trên repository, minh chứng phân công và những mục cần Gia Vỉ hoặc các thành viên tự hoàn thiện. Bảng tiến độ ghi tên “Nguyễn Gia Vĩ”; tài liệu này sử dụng “Nguyễn Gia Vỉ” theo tên bạn xác nhận và cấu hình tác giả Git.

## 1. Căn cứ phân công

- [Bảng Sprint của dự án](https://docs.google.com/spreadsheets/d/1supQWqweERLhSUhSTDDGnX0ru_EZN7QhuBsSjHI6MsY/edit?gid=1473539043#gid=1473539043): tab **Sprint 1**, hàng 13; **Sprint 2**, hàng 31–36; **Sprint 3 - Báo Cáo & QA**, hàng 20–23. Các cột B, D, F, J lần lượt ghi nội dung, người phụ trách, trạng thái và tiêu chí hoàn thành.
- [Bảng công việc giai đoạn đầu](https://docs.google.com/spreadsheets/d/1lT3UqBkCyiARo2Cbco4eyUC3nz2Ap3cNaJWGwgaN6kE/edit?gid=0#gid=0): tab **Tuần 2**, hàng 2 giao Use Case/Class cho Vĩ và Tâm. Tab Tổng quan chủ yếu là khung công việc cả nhóm, chưa thể hiện đóng góp cá nhân chi tiết.
- `Task_teacher_demand.docx`: phân công Gia Vỉ dọn code, tham gia nhật ký AI, tổng hợp mục 1, 4, 5 cùng Tâm và chuẩn bị bảo vệ cá nhân.
- `TieuChiDanhGia_DoAnMonHoc_SinhVien.docx`: năm ví dụ sửa mã tại chỗ và các yêu cầu về sản phẩm, kiểm thử, lịch sử Git, minh bạch AI.

Hai bảng Google Sheets là bằng chứng **phân công và trạng thái được ghi trên bảng**. Chúng không chứa lịch sử prompt hoặc tỷ lệ dùng AI. Không thể dùng số task hay số commit để suy ra tỷ lệ AI hoặc điểm đánh giá chéo.

## 2. Phần việc của Gia Vỉ theo bảng Sprint

| Giai đoạn | Nội dung được giao | Trạng thái trong bảng khi đọc | Minh chứng cần dùng khi báo cáo |
| --- | --- | --- | --- |
| Sprint 1 | Use Case và Class Diagram | Hoàn thành | Sơ đồ thực tế trong báo cáo; bảng tuần đầu ghi làm cùng Tâm |
| Sprint 2 | EmbeddingService, vector 1536 chiều, cache MongoDB | Hoàn thành | `EmbeddingService`, `ProductEmbeddingDocument`, repository và các commit bên dưới |
| Sprint 2 | VectorStoreService, Milvus và VectorIndexJob | Hoàn thành | Collection, index IP/IVF_FLAT, lịch chạy và xử lý khi Milvus lỗi |
| Sprint 2 | RecommendationService và REST API | Hoàn thành | Luồng lấy vector, chọn ứng viên, kiểm tra sản phẩm active, fallback và reindex |
| Sprint 2 | Carousel Có thể bạn thích | Hoàn thành | JavaScript recommendation, giao diện chi tiết và trạng thái tải/lỗi |
| Sprint 2 | Giỏ hàng, checkout, lịch sử đơn và các tag liên quan | Hoàn thành | Giao diện và controller/service đang có; giải thích các phương thức thanh toán theo cấu hình chạy thực tế |
| Sprint 2 | Admin sửa số lượng sản phẩm trong đơn UC29 và thử Gmail SMTP thật | Đang làm | Chưa đánh dấu hoàn thành. Cần kiểm tra cả nghiệp vụ tính tiền/tồn kho và kết quả gửi SMTP thật |
| Sprint 3 | Chương 2, khảo sát, F01–F12 và phi chức năng | Hoàn thành | Nội dung Word đã đối chiếu với mã |
| Sprint 3 | Bảng BR01–BR08, sửa BR02 và tham chiếu BR ở Bảng 3.5 | Đang làm | Cần rà soát đúng bảng và tham chiếu cuối cùng trong Word |
| Sprint 3 | Use Case tổng quát/phân rã, đặc tả UC01–UC06 | Hoàn thành | Sơ đồ và bảng đặc tả, kiểm tra không mâu thuẫn với xác minh email và checkout |
| Sprint 3 | Activity/Sequence của đăng ký và đặt hàng/thanh toán | Hoàn thành | Sơ đồ phải thể hiện đúng nhánh COD/VNPay/QR có trong mã và điều kiện sử dụng |

Tab Tổng Quan Dự Án ghi 11 task của Vĩ, 9 hoàn thành và 2 đang làm. Đây là số liệu của bảng tại thời điểm đọc, không phải xác nhận độc lập rằng mọi chức năng đã chạy đúng.

Tên nhóm trong bảng quản lý là “WWW-A+”, trong báo cáo trước đó là Nhóm 11. Khi nộp, nhóm cần thống nhất mã nhóm chính thức. Bảng tuần đầu còn ghi MSSV của Phú trùng Tài; bảng Sprint ghi Phú là 23659711. Không dùng dòng trùng đó để điền hồ sơ.

## 3. Dọn code đã thực hiện

Commit: **`a16f71a` — `refactor(cleanup): remove unused imports and clarify service dependencies`**.

| Tệp | Thay đổi | Lý do và giới hạn |
| --- | --- | --- |
| `service/ai/JdbcChatMemory.java` | Bỏ import `ArrayList` | Không còn tham chiếu trong lớp |
| `service/catalog/HomePersonalization.java` | Bỏ import `Collectors` | Đang dùng `Stream.toList()`, không dùng `Collectors` |
| `service/order/SupportService.java` | Bỏ trường `stockManager`, dùng `entityManager` cho thao tác refresh biến thể | Hai trường đều được inject bằng `@PersistenceContext` với cấu hình mặc định; giữ nguyên transaction và `PESSIMISTIC_WRITE` |
| `service/ai/ChatbotService.java` | Đổi tên private method `autoMatchProductsIfEmpty` thành `completeSuggestedProductIds` | Hàm có thể bổ sung sản phẩm dù danh sách ban đầu đã có ID; tên cũ mô tả thiếu hành vi |
| `service/vector/RecommendationService.java` | Đổi `embeddingRepo`, `queryVecOpt`, `vecOpt`, `anchorCatId`, `candidateCatId` thành tên đầy đủ | Dễ giải thích vai trò biến; giữ nguyên thuật toán, API và cách chọn sản phẩm |

Không đổi package `iuh.fit.www_phone_ver1`: package hiện tại đã thống nhất. Không xóa phương thức chỉ vì không thấy controller gọi trực tiếp. Chẳng hạn `EmbeddingService.embed()` vẫn được test sử dụng; constructor phục vụ test, callback Spring và getter Lombok cũng không thể kết luận là mã chết bằng đếm tên đơn giản.

### Kết quả kiểm tra

Ngày 30/11/2026, chạy toàn bộ bộ test hiện có sau refactor:

**171 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS.**

Các bài test có liên quan gồm `JdbcChatMemoryTests`, `AiModuleUnitTests`, `RecommendationServiceTests`, `VectorStoreServiceTests` và `StoreJourneysTests`. `StoreJourneysTests` có tình huống kiểm tra hàng trả, nhập lại tồn kho và ngăn kiểm tra lặp.

Lệnh PowerShell dùng để kiểm tra:

```powershell
mvn.cmd -B test `
  '-Dapp.milvus.enabled=false' `
  '-Dspring.ai.openai.api-key=placeholder' `
  '-Dspring.ai.openai.chat.enabled=false' `
  '-Dapp.mail.enabled=false' `
  '-Dspring.mongodb.uri=mongodb://127.0.0.1:1/rubric_review?serverSelectionTimeoutMS=100'
```

Đây là kiểm thử tự động với các tích hợp bên ngoài được tắt hoặc mô phỏng. Kết quả này không chứng minh đã gửi Gmail thật, gọi AI thật, thanh toán VNPay thật hay kết nối Milvus thật. Nhật ký chạy ở `target/vi-clean-code-tests.log`, không đưa log máy cá nhân lên Git.

## 4. Commit cũ làm căn cứ đóng góp

Các commit dưới đây nằm trong lịch sử nhánh hiện tại và mang tác giả Git Nguyễn Gia Vỉ. Tác giả commit là minh chứng Git, chưa đủ để xác định phần nào do AI hỗ trợ.

| Commit | Ngày Git | Nội dung có thể mở để trình bày |
| --- | --- | --- |
| `505a2bb` | 18/11/2026 | Milvus SDK, Docker Compose và cấu hình vector |
| `fe3733c` | 18/11/2026 | EmbeddingService, MongoDB cache, VectorStoreService |
| `3e2f3f9` | 18/11/2026 | RecommendationService, VectorIndexJob, REST API |
| `e99a215` | 18/11/2026 | Tích hợp carousel recommendation |
| `629c3d1` | 18/11/2026 | Unit/integration test recommendation |
| `cbde10c` | 18/11/2026 | Timeout/cooldown Milvus và tách không gian embedding |
| `6fe3221` | 18/11/2026 | Ưu tiên cùng loại, transaction đọc ngắn và đồng bộ vector |
| `7441fe7` | 18/11/2026 | Placeholder, fallback giao diện Swiper và skeleton |
| `9d11464` | 18/11/2026 | Các sửa đổi API, checkout, VNPay, session và tracking |
| `a178f19` | 18/11/2026 | Mở rộng kiểm thử vector/API/hệ thống |

Mở bằng `git show <commit>` để đọc diff. Không ghi lại ngày dùng AI từ ngày commit nếu không có lịch sử hội thoại tương ứng. Không viết lại, squash hoặc tạo thêm các commit giả cho thời gian trước.

## 5. Nhật ký AI và phiếu đánh giá

- [Nhật ký AI theo sáu mục của mẫu](ho-so-ai/NHAT_KY_AI_NHOM_11.md): đã điền thông tin có căn cứ và các lần hỗ trợ trong phiên hiện tại; các thành viên bổ sung lịch sử thật của mình.
- Phiếu đánh giá cá nhân nằm tại `target/submission-private/DANH_GIA_CHEO_NGUYEN_GIA_VI.md`, đã mở rộng đủ năm người. Điểm, phần trăm, nhận xét đánh giá và chữ ký để trống. Tệp nằm trong thư mục được Git bỏ qua.
- [Hướng dẫn hiểu tracking, vector và AI](HUONG_DAN_BAO_VE_TRACKING_VECTOR_AI.md): dùng để đọc luồng xử lý và luyện nói lại bằng lời của mình.

Các tệp Markdown chuẩn bị nội dung để chuyển vào hai mẫu Word của giảng viên; chưa thay thế yêu cầu nộp đúng mẫu `.docx`. Trước khi nộp, giữ nguyên sáu mục và các bảng của mẫu, mở rộng các cột/hàng thành năm người, bỏ dòng ví dụ và các ghi chú bản nháp.

## 6. Năm bài luyện sửa tại chỗ trong 15–20 phút

Năm dạng dưới đây bám theo ví dụ trong file tiêu chí. Đây là bài tự luyện, chưa được thực hiện vào mã chính. Khi luyện, tắt AI, tự sửa trên nhánh riêng và tự kiểm tra. Đọc hướng dẫn không được tính là đã hoàn thành bài luyện.

### Bài 1 Thêm trường và validation

Đề: thêm `originCountry` vào sản phẩm, bắt buộc nhập và tối đa 80 ký tự. Có endpoint JSON tạo/cập nhật nhận DTO với `@Valid`, dữ liệu sai phải trả HTTP 400 kèm thông điệp.

Các nơi cần tự tìm: `entity/Product.java`, `dto/catalog/ProductForm.java`, `service/catalog/CatalogService.java`, controller lưu sản phẩm, Flyway migration và biểu mẫu JSP. Chú ý controller quản trị hiện tại trả view khi `BindingResult` có lỗi; không được kết luận cơ chế trả view đó đã đáp ứng yêu cầu HTTP 400 JSON.

Tự thử tên nước hợp lệ, chuỗi toàn khoảng trắng, quá 80 ký tự và trường bị thiếu. Với dữ liệu cũ, phải có cách bổ sung dữ liệu phù hợp trước khi áp đặt cột bắt buộc.

### Bài 2 Thêm tìm kiếm có phân trang và sắp xếp

Đề: thêm `GET /api/products/search?q=...&page=0&size=12&sort=price,asc`, chỉ trả sản phẩm active và dùng DTO.

Các nơi cần tự tìm: `ProductRepository`, `CatalogFilter`, service catalog và DTO trả sản phẩm. Giới hạn `size`, xử lý `page` âm và chỉ chấp nhận các trường sort được cho phép. Quy định rõ truy vấn rỗng trả danh sách hay trả lỗi.

Tự thử trang đầu, trang cuối, trang vượt dữ liệu, từ khóa không khớp, sort tăng/giảm và `size` quá lớn. Giải thích được trang trong Spring bắt đầu từ 0.

### Bài 3 Thay đổi quyền truy cập API

Đề: thêm một API xóa sản phẩm và chỉ cho ADMIN truy cập, đồng thời giữ quy tắc xóa mềm của service khi sản phẩm đã có đơn hàng.

Các nơi cần tự tìm: `config/SecurityConfig.java`, controller và `CatalogService`. Đặt matcher cụ thể trước matcher tổng quát. Nếu đang dùng session, kiểm tra CSRF khi test phương thức thay đổi dữ liệu.

Tự thử Guest, CUSTOMER và ADMIN với dữ liệu và CSRF phù hợp. Phân biệt lỗi thiếu đăng nhập, thiếu quyền và thiếu CSRF. Có sẵn quy tắc `/admin/**` yêu cầu ADMIN, nên chỉ thêm một API dưới `/admin` mà không giải thích matcher chưa cho thấy đã hiểu bài.

### Bài 4 Viết truy vấn repository

Đề: thêm truy vấn tìm sản phẩm active theo hãng, trong khoảng giá, có `Pageable`. Có thể dùng derived query hoặc `@Query`.

Giải thích rõ điều kiện `status = 1`, hãng không phân biệt hoa thường và hai đầu khoảng giá có được tính hay không. Đặt validation và nghiệp vụ ở service/controller phù hợp, không dồn toàn bộ vào repository.

Tự thử giá đúng biên, `min > max`, hãng không tồn tại và sản phẩm đã ẩn. Trả DTO để tránh kéo cả quan hệ entity ra JSON.

### Bài 5 Xử lý ngoại lệ bằng RestControllerAdvice

Đề: thêm ngoại lệ xung đột nghiệp vụ cho một REST API, trả HTTP 409 với body có thông điệp rõ ràng.

Các nơi cần tự tìm: package `controller/api`, handler hiện có và service gây lỗi. Hiện `RecommendationController` có handler cục bộ cho ID sai kiểu; `UploadExceptionHandler` là `@ControllerAdvice` trả redirect cho MVC. Cần phân biệt hai kiểu này với một `@RestControllerAdvice` trả JSON.

Tự thử lỗi dự kiến và một yêu cầu hợp lệ. Không bắt tất cả `Exception` rồi trả 200, không gửi stack trace hoặc thông tin kết nối cho khách. Giới hạn advice vào REST API nếu không muốn thay đổi xử lý lỗi của các trang JSP.

## 7. Phần Gia Vỉ cần hoàn tất trước khi nộp

- Tự chấm bảy tiêu chí cho đủ năm người, ghi tỷ lệ đóng góp tổng bằng 100%, nhận xét và ký phiếu cá nhân. Nộp riêng lên LMS.
- Tự xác nhận các dòng nhật ký của mình, bổ sung lịch sử prompt thật của những lần trước. Mời các thành viên tự điền phần của họ vào file chung.
- Cùng Tâm tổng hợp phần trăm theo sáu nhóm công việc. Mỗi dòng phải cộng thành 100% sau khi nhóm thống nhất cách tính.
- Đọc, chỉnh bản tự đánh giá để phản ánh đúng trải nghiệm của nhóm. Mỗi người tự ký cam kết sau khi đã kiểm tra nội dung.
- Chuyển nội dung vào Word theo mẫu của giảng viên và kiểm tra lại trang/bảng. Không nộp ghi chú bản nháp hoặc dữ liệu còn thiếu như hồ sơ hoàn chỉnh.
- Tự luyện năm dạng sửa mã và đọc chéo Security, JPA, service đặt hàng, tracking, AI và vector. Chưa có bằng chứng hoàn thành luyện tập chỉ từ các tệp hướng dẫn.
- Dùng nhánh `refactor/vi-clean-code` để nhóm xem diff và tích hợp theo quy trình Git. Giữ nguyên lịch sử commit. Hồ sơ đánh giá chéo cá nhân không thuộc nội dung chia sẻ trên Git.
