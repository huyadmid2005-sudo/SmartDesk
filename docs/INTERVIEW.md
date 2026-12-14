# Kịch bản phỏng vấn — SmartDesk v1.0

## Giới thiệu 60–90 giây
Em xây dựng SmartDesk, hệ thống quản lý yêu cầu hỗ trợ nội bộ doanh nghiệp. Bài toán là yêu cầu đang được gửi qua nhiều kênh, thiếu người chịu trách nhiệm và khó theo dõi tiến độ. Hệ thống chuẩn hóa quy trình từ tạo yêu cầu đến phân công, xử lý, đóng và đánh giá. Em thiết kế năm vai trò nghiệp vụ và phân quyền theo phạm vi phòng ban. Frontend sử dụng Next.js, backend Spring Boot và MySQL; AI Service độc lập bằng FastAPI. AI hỗ trợ phân loại, đề xuất ưu tiên, đề xuất nhân viên, tra cứu kho tri thức và tóm tắt. AI không tự thay đổi dữ liệu nghiệp vụ. Em ưu tiên demo end-to-end và có cấu hình Docker Compose để giảm bước cài đặt.

Chỉ nói phần bạn đã hiểu và thực sự thực hiện. Nếu chưa chạy được Docker, không nói rằng đã triển khai thành công. Nêu rõ bộ dữ liệu tổng hợp và LLM tùy chọn.

## Demo 5–7 phút
1. Employee gửi câu hỏi wifi trong Assistant, chỉ ra nguồn và fallback extractive.
2. Tạo Ticket `wifi mất mạng`, mô tả `Xin hỗ trợ.`; AI phân loại -> áp dụng -> gửi.
3. Manager tìm Ticket, AI xếp hạng Agent, chọn và phân công; giải thích quyền và điều kiện.
4. Đăng nhập Agent vừa chọn; tiếp nhận, tóm tắt, giải quyết.
5. Employee xác nhận đóng và đánh giá.
6. Director xem báo cáo, KPI và AI Analytics. Admin xem quản lý nhóm/phân quyền nếu còn thời gian.

## Câu hỏi thường gặp
| Câu hỏi | Trả lời gợi ý |
|---|---|
| Tại sao tách FastAPI? | Python thuận tiện thư viện ML/NLP, dễ mở rộng mô hình. Spring Boot giữ quyền và transaction, không phụ thuộc Python cho nghiệp vụ thường. |
| Đây có phải microservices? | Backend nghiệp vụ là modular monolith, AI là service độc lập. Không nên gọi đây là hệ thống microservices hoàn chỉnh. |
| Tại sao chọn MySQL? | Quan hệ nhiều bảng, cần FK, uniqueness và transaction cho Ticket, quyền và lịch sử. |
| Làm sao chống tạo trùng? | Idempotency key theo user, unique và hash payload trong transaction; cùng key và khác payload trả conflict. |
| Làm sao tránh cập nhật đè? | Version và row lock; nếu dữ liệu thay đổi, client tải lại trước khi thao tác. |
| Tại sao JWT và Refresh Token? | Access token ngắn hạn; refresh token lưu hash DB và cookie HttpOnly. Kiểm tra phiên và quyền hiện tại phía server. |
| Role và Permission khác nhau? | Role là nhóm nhiệm vụ, Permission là quyền thao tác. Còn cần kiểm tra scope theo phòng ban/assignee. |
| Vì sao phân loại một nhãn? | Dự đoán request type, ánh xạ category và department để tránh kết quả mâu thuẫn; xác minh ID active ở Java. |
| AI Classification hoạt động thế nào? | TF-IDF character n-gram, Naive Bayes; train 1.050, validation 150, test 300 mẫu tổng hợp. Accuracy test 94,33%, chưa đại diện dữ liệu doanh nghiệp. |
| Agent scoring? | 50% kỹ năng, 30% workload, 20% chất lượng; thiếu kỹ năng dùng neutral 50; đề xuất không thay cho quyết định Manager. |
| RAG là gì? | Retrieval tài liệu trong phạm vi, thêm context vào prompt, LLM sinh câu trả lời kèm nguồn. Demo mặc định extractive để không cần model local. |
| AI bị lỗi thì sao? | Trả lỗi AI riêng, thao tác Ticket vẫn thủ công. Không tự gọi lại vô hạn. |
| Chỉ số hoàn thành tính thế nào? | Số đã đóng thuộc nhóm tạo trong kỳ chia số tạo trong kỳ, khác tổng đóng trong kỳ. |
| Hướng cải tiến? | Dữ liệu thật đã ẩn danh, đánh giá model thực tế, KB CRUD, SLA, tích hợp SMTP/antivirus, observability, production TLS và kiểm thử đồng thời. |

## CV (mẫu, điều chỉnh theo đóng góp thực tế)
SmartDesk — Internal Helpdesk & AI Assistant | Java Spring Boot, Next.js, MySQL, FastAPI, Docker
- Phân tích yêu cầu, xây dựng mô hình phân quyền 5 vai trò và quy trình quản lý Ticket end-to-end.
- Xây dựng REST API, giao diện điều phối yêu cầu, dashboard và tích hợp AI phân loại/đề xuất/truy xuất tri thức.
- Thiết kế cơ sở dữ liệu quan hệ, cơ chế chống trùng, kiểm soát cập nhật và cấu hình Docker Compose.

Không ghi kinh nghiệm vận hành production hoặc tuyên bố đã chạy toàn bộ project nếu chưa xác minh trên máy.
