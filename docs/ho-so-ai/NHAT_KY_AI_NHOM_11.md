# Nhật ký sử dụng AI đồ án môn học

Lập trình WWW Java. Bản nội dung theo sáu mục của `MauNhatKyAI_SinhVien.docx`, chuẩn bị ngày 30/11/2026.

**Trạng thái:** đang tổng hợp. Các dòng hiện có ghi nhận hỗ trợ AI trong phiên làm việc của Gia Vỉ. Chưa có lịch sử AI đầy đủ của năm người, chưa có tỷ lệ được nhóm xác nhận và chưa có chữ ký. Không xem đây là hồ sơ đã hoàn tất để nộp.

## 1. Thông tin nhóm

| Thông tin | Nội dung |
| --- | --- |
| Tên đề tài | Hệ thống website giới thiệu và bán điện thoại PTV Mobile |
| Mã nhóm / Lớp | Nhóm 11 / DHKTPM19A theo báo cáo nhóm; đối chiếu lại mã chính thức khi nộp vì bảng Sprint đang dùng tên WWW-A+ |
| Link repository Git | https://github.com/nctdev-51/DO_AN_REACT_WWW_PHONE |
| Thành viên MSSV – Họ tên – Vai trò | 23674581 – Nguyễn Chí Tâm – Nhóm trưởng, catalog/search, tích hợp và kiến trúc; 23676851 – Trương Khả Tú – Hạ tầng, UI và thiết kế dữ liệu; 23676951 – Nguyễn Gia Vỉ – Recommendation/Vector DB, giao diện checkout, Chương 2 và Use Case; 23701841 – Nguyễn Tấn Tài – AI description/chatbot, một phần UI và báo cáo; 23659711 – Nguyễn Gia Phú – Tracking/analytics, vận hành quản trị và nội dung bảo mật. Vai trò theo bảng Sprint, cần đối chiếu các thay đổi phân công trước khi nộp. |
| Công cụ AI đã dùng | Xác nhận trong phiên này: ChatGPT/Codex. Mỗi thành viên tự bổ sung công cụ thực tế đã dùng trước đây; không đánh dấu công cụ chỉ vì được nhắc trong mẫu. |

Nguồn phân công: [Bảng Sprint dự án](https://docs.google.com/spreadsheets/d/1supQWqweERLhSUhSTDDGnX0ru_EZN7QhuBsSjHI6MsY/edit?gid=1473539043#gid=1473539043), tab Tổng Quan Dự Án và các tab Sprint; [bảng công việc giai đoạn đầu](https://docs.google.com/spreadsheets/d/1lT3UqBkCyiARo2Cbco4eyUC3nz2Ap3cNaJWGwgaN6kE/edit?gid=0#gid=0), tab Tuần 2. Các nguồn này không ghi mức sử dụng AI.

## 2. Lưu ý khi ghi nhật ký

- Ghi trong lúc làm, không viết lại vào cuối kỳ. Mỗi lần dùng AI cho một việc đáng kể là một mục.
- Dán prompt chính, rút gọn nếu dài; không cần dán toàn bộ câu trả lời của AI.
- Quan trọng nhất là cột “AI sai ở đâu / em đã sửa gì”. Ghi đúng lỗi và cách kiểm chứng. Nếu chưa xác nhận được lỗi do AI, không tự gán một lỗi của hệ thống cho AI.
- Không khai báo hoặc khai báo không khớp với mã và lịch sử Git có thể làm phần đánh giá quy trình không được tính, theo hướng dẫn của giảng viên.

## 3. Bảng nhật ký

Các prompt dưới đây lấy từ yêu cầu trong phiên làm việc này. AI trực tiếp đọc/sửa tệp và chạy kiểm tra theo yêu cầu của Gia Vỉ. Các thao tác này chưa chứng minh Gia Vỉ đã tự giải thích hoặc tự sửa được mã khi không dùng AI.

| # | Ngày | Người dùng | Mục đích | Prompt chính | AI sai ở đâu / em đã sửa gì | File / commit |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 30/11/2026 | Nguyễn Gia Vỉ, 23676951 | Soạn tài liệu hiểu luồng tracking, vector và AI để chuẩn bị bảo vệ | “tạo 1 file md, giải thích user tracking, vector db và AI trong dự án. giải thích chi tiết dễ hiểu để có thể trình bày lại với giảng viên, nhất là quy trình thực hiện của nó” | AI đối chiếu code để phân biệt chatbot với recommendation: chatbot hiện không truy vấn Milvus; recommendation mới dùng vector. Tài liệu cũng phân biệt embedding local với mô hình OpenAI và sự kiện PURCHASE với thanh toán thành công. Chưa có lỗi AI đã được Gia Vỉ xác nhận tự sửa ở dòng này; Gia Vỉ cần đọc và kiểm tra lại tài liệu trước khi ký. | `docs/HUONG_DAN_BAO_VE_TRACKING_VECTOR_AI.md`; dùng đường dẫn tệp làm minh chứng |
| 2 | 30/11/2026 | Nguyễn Gia Vỉ, 23676951 | Dọn code theo nhánh được giao | “làm task này theo tôi”, kèm `Task_teacher_demand.docx` | AI dùng tìm kiếm tĩnh để tìm ứng viên dư thừa, sau đó đọc tham chiếu trong mã và test trước khi sửa. Không xóa `EmbeddingService.embed()` vì test vẫn gọi; không xóa callback Spring hoặc getter chỉ do ít thấy tên. Thay đổi thực tế gồm bỏ hai import, gộp `EntityManager` cùng cấu hình, đổi tên private method chatbot và tên biến recommendation. AI chạy 171 test thành công. Chưa có lỗi AI được xác nhận do Gia Vỉ tự sửa trong lần này. | Commit `a16f71a`; chi tiết trong `docs/GIA_VI_TASK_GIANG_VIEN.md`; log kiểm tra tại máy `target/vi-clean-code-tests.log` |
| 3 | 30/11/2026 | Nguyễn Gia Vỉ, 23676951 | Đối chiếu phân công và chuẩn bị nội dung nhật ký AI, phiếu đánh giá, tự đánh giá | “trong 2 link này”, kèm hai bảng Google Sheets quản lý công việc | AI đọc toàn bộ các tab, đối chiếu Git và chỉ dùng bảng để xác định phân công. Bảng không có prompt, tỷ lệ AI hoặc điểm đánh giá chéo; những mục đó được để chờ người có liên quan tự điền. Cần nhóm kiểm tra bản tự đánh giá; đây là nội dung AI hỗ trợ soạn, chưa phải xác nhận trải nghiệm của mọi thành viên. | Tệp nhật ký này; `docs/GIA_VI_TASK_GIANG_VIEN.md`; phiếu riêng tại máy trong `target/submission-private/` |
| 4 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [AI sai gì, ai phát hiện, sửa ở đâu, kiểm chứng thế nào; không tự bịa lỗi] | [Tệp / commit đã kiểm tra] |
| 5 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [Nội dung thực tế] | [Tệp / commit] |
| 6 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [Nội dung thực tế] | [Tệp / commit] |
| 7 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [Nội dung thực tế] | [Tệp / commit] |
| 8 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [Nội dung thực tế] | [Tệp / commit] |
| 9 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [Nội dung thực tế] | [Tệp / commit] |
| 10 | [Tự điền ngày thật] | [Thành viên] | [Việc thực tế đã dùng AI] | [Prompt thật hoặc bản rút gọn trung thực] | [Nội dung thực tế] | [Tệp / commit] |

Các commit `fe3733c`, `3e2f3f9`, `cbde10c`, `6fe3221`, `629c3d1` là đầu mối để Gia Vỉ mở lại mã và lịch sử hội thoại của mình. Chúng chưa được điền thành các lần dùng AI vì ngày commit và nội dung sửa không chứng minh công cụ, prompt, mức hỗ trợ hoặc người phát hiện lỗi.

Khi chuyển vào mẫu Word, bỏ các dòng chờ chưa sử dụng và thêm đủ dòng cho lịch sử thật của từng người. Không giữ dòng ví dụ của mẫu như một lần dùng AI của nhóm.

## 4. Tổng hợp mức độ sử dụng AI

| Phần việc | Tự làm (%) | Có AI hỗ trợ (%) | Ghi chú |
| --- | --- | --- | --- |
| Thiết kế CSDL / entity | Chờ nhóm xác nhận | Chờ nhóm xác nhận | Các thành viên đối chiếu thiết kế, mã và lịch sử trao đổi thật |
| Repository / Service | Chờ nhóm xác nhận | Chờ nhóm xác nhận | Phiên này AI hỗ trợ đọc và refactor một số service; chưa đủ để tính tỷ lệ cả dự án |
| Controller / REST API | Chờ nhóm xác nhận | Chờ nhóm xác nhận | Cần khai báo mức hỗ trợ khi xây API và xử lý lỗi |
| Bảo mật Spring Security | Chờ nhóm xác nhận | Chờ nhóm xác nhận | Cần khai báo từ người trực tiếp làm; việc AI đọc cấu hình không có nghĩa AI viết toàn bộ cấu hình |
| Kiểm thử | Chờ nhóm xác nhận | Chờ nhóm xác nhận | Phiên này AI chạy bộ test có sẵn; không ghi là đã tự viết 171 test trong lần này |
| Giao diện / tài liệu | Chờ nhóm xác nhận | Chờ nhóm xác nhận | Có AI hỗ trợ soạn hướng dẫn và các nội dung hồ sơ trong phiên này |

Nguyễn Chí Tâm và Nguyễn Gia Vỉ tổng hợp sau khi từng thành viên cung cấp dữ liệu. Với mỗi dòng, thống nhất cùng một cách tính, ghi lý do ước lượng và bảo đảm hai cột cộng thành 100%. Không lấy tỷ lệ task hoàn thành 81,8% hoặc tỷ lệ commit để điền vào cột AI.

## 5. Báo cáo tự đánh giá 1–2 trang

*Bản nội dung để nhóm đọc và chỉnh trước khi ký. Phần này do AI hỗ trợ soạn từ mã nguồn, kết quả kiểm tra và yêu cầu hiện tại. Những câu về mức độ hiểu biết và trải nghiệm phải được từng người xác nhận. Khi chuyển sang Word cần kiểm tra độ dài thực tế theo font, lề và cỡ chữ của mẫu.*

### AI đã giúp nhóm hiệu quả nhất ở việc gì Vì sao

Qua lần rà soát hiện tại, AI hỗ trợ rõ nhất ở việc đọc liên kết giữa nhiều tệp và chuẩn bị nội dung giải thích hệ thống. Dự án có dữ liệu nghiệp vụ trong MariaDB, sự kiện và cache embedding trong MongoDB, đồng thời dùng Milvus cho tìm sản phẩm tương tự. Nếu chỉ đọc tên lớp hoặc danh sách công nghệ, người đọc dễ gộp các luồng này thành một chức năng AI chung. Việc lần theo controller, service, repository và các tệp JavaScript giúp nội dung trình bày cụ thể hơn: yêu cầu bắt đầu từ đâu, dữ liệu được lấy ở đâu và khi dịch vụ ngoài gặp lỗi thì hệ thống tiếp tục xử lý như thế nào.

Đối với phần Recommendation của Gia Vỉ, tài liệu đã mô tả quá trình chuyển thông tin sản phẩm thành vector, kiểm tra cache theo nội dung và provider, tìm ứng viên trong Milvus, rồi đọc lại sản phẩm từ dữ liệu nghiệp vụ trước khi trả kết quả. Khi Milvus không sẵn sàng, service dùng quy tắc chọn sản phẩm dự phòng. AI cũng hỗ trợ so sánh nội dung phân công trên hai bảng tiến độ với các commit đang có, nhờ đó hồ sơ có đường dẫn để người xem mở lại phần việc cụ thể. Những nội dung này giúp nhóm có cơ sở chuẩn bị, nhưng các thành viên vẫn cần đọc lại mã và tự trình bày.

### Ở đâu AI không giúp được hoặc làm sai Nhóm phát hiện bằng cách nào

Giới hạn rõ nhất trong lần làm này là AI không biết toàn bộ quá trình làm việc của năm người. Hai bảng Google Sheets ghi ai được giao việc gì và trạng thái công việc, không ghi prompt đã sử dụng hoặc mức độ đóng góp thực tế trong từng lần sửa mã. Vì vậy, không thể từ hai bảng này tự điền phần trăm sử dụng AI, tự chấm điểm các thành viên hoặc khẳng định một lỗi cũ là do AI sinh ra. Những nội dung đó đang được để chờ người trực tiếp thực hiện cung cấp và xác nhận.

Khi rà soát mã dư, việc tìm kiếm tên phương thức cũng chỉ tạo danh sách để kiểm tra, chưa đủ để quyết định xóa. Có phương thức không được controller gọi nhưng vẫn được test dùng. Có phương thức được Spring gọi qua annotation hoặc phục vụ việc ánh xạ dữ liệu. Trong lần này, AI đã đối chiếu thêm mã kiểm thử và giữ lại các trường hợp còn được sử dụng. Đây là ví dụ cho thấy một nhận xét tự động cần được kiểm tra theo ngữ cảnh của framework.

Sau refactor, bộ kiểm thử hiện có chạy 171 bài, không có lỗi và không có bài bị bỏ qua. Tuy nhiên, các dịch vụ bên ngoài đã được tắt hoặc mô phỏng trong lần chạy này. Nhóm không dùng kết quả đó để kết luận rằng Gmail SMTP, OpenAI, Milvus hoặc thanh toán thực đã được kiểm tra thành công. Chưa có một trường hợp AI sinh sai rồi Gia Vỉ tự sửa được xác nhận trong nhật ký hiện tại; nhóm cần bổ sung bằng chứng thật từ lịch sử làm việc, thay vì viết một ví dụ cho đủ biểu mẫu.

### Kiến thức nào cần nắm rõ qua quá trình kiểm tra mã

Các nội dung cần từng thành viên tự giải thích gồm vai trò của DTO, vị trí đặt transaction và sự khác nhau giữa dữ liệu nghiệp vụ với dữ liệu phục vụ tìm kiếm. Với Recommendation, sản phẩm gốc vẫn phải được đọc và kiểm tra trạng thái trước khi trả cho giao diện. Vector gần nhau không thay thế việc kiểm tra sản phẩm còn được bán. Hai vector cùng số chiều cũng chưa chắc thuộc cùng không gian biểu diễn nếu được tạo từ provider hoặc mô hình khác nhau.

Một điểm cần hiểu nữa là chatbot hiện tại và recommendation là hai luồng riêng. Chatbot lấy ngữ cảnh sản phẩm, lịch sử hội thoại và nội dung hướng dẫn để tạo câu trả lời; mã hiện tại không gọi Milvus trong luồng chat. Tương tự, dữ liệu tracking phản ánh các sự kiện do ứng dụng ghi nhận, nên phải đọc vị trí phát sự kiện mới biết con số đang đo điều gì. Ví dụ, sự kiện PURCHASE được ghi khi tạo đơn không đồng nghĩa giao dịch đã thanh toán thành công. Các thành viên chỉ xác nhận đã hiểu các điểm này sau khi tự mở mã và giải thích được bằng lời của mình.

### Nếu làm lại đồ án nhóm sẽ dùng AI khác đi như thế nào

Đề xuất cho những lần làm tiếp theo là ghi nhật ký ngay sau một việc đáng kể, lưu prompt chính cùng tệp hoặc commit liên quan. Mỗi thay đổi nên có phạm vi nhỏ để dễ đọc diff và kiểm tra. Với phần do AI gợi ý, người phụ trách cần tự mô tả đầu vào, đầu ra, trường hợp lỗi và cách xác nhận kết quả trước khi đưa vào nhánh dùng chung. Việc ghi nhật ký như vậy cũng giúp phần tự đánh giá dựa trên quá trình thật, tránh đến cuối kỳ mới cố nhớ lại.

Nhóm cũng cần dành thời gian luyện sửa mã không dùng AI. Các bài về validation, phân trang, phân quyền, repository query và xử lý ngoại lệ nên được từng người tự làm trong khoảng thời gian giảng viên yêu cầu. Tài liệu AI có thể hỗ trợ chuẩn bị kiến thức, còn năng lực bảo vệ phải thể hiện ở việc tự đọc, tự giải thích và tự chỉnh sửa được mã của dự án.

## 6. Cam kết

Chúng em cam kết nội dung nhật ký trên là trung thực, phản ánh đúng việc sử dụng AI trong đồ án, và mỗi thành viên có thể giải thích, chỉnh sửa phần mã mình phụ trách khi được yêu cầu.

**Chưa ký:** chỉ ký sau khi đã hoàn thiện các nội dung còn thiếu và kiểm tra đúng phần mình. AI không ký hoặc xác nhận thay thành viên.

| Thành viên 1 | Thành viên 2 | Thành viên 3 | Thành viên 4 | Thành viên 5 |
| --- | --- | --- | --- | --- |
| Nguyễn Chí Tâm | Trương Khả Tú | Nguyễn Gia Vỉ | Nguyễn Tấn Tài | Nguyễn Gia Phú |
| [Tự ký, ghi rõ họ tên] | [Tự ký, ghi rõ họ tên] | [Tự ký, ghi rõ họ tên] | [Tự ký, ghi rõ họ tên] | [Tự ký, ghi rõ họ tên] |
