# SmartDesk — Tổng hợp phân tích và thiết kế v1.0

## 1. Bối cảnh, mục tiêu và phạm vi
Doanh nghiệp cần một đầu mối tiếp nhận sự cố và yêu cầu nội bộ giữa phòng ban. Mục tiêu: chuẩn hóa luồng xử lý, minh bạch tiến độ, giảm việc hỏi lặp lại, đo chất lượng hỗ trợ. MVP phục vụ một doanh nghiệp, chưa hỗ trợ multi-tenant, SLA nâng cao, quy trình duyệt nhiều cấp. AI trợ giúp chứ không tự quyết định nghiệp vụ.

## 2. Actor và use case
| Actor | Use case chính |
|---|---|
| Employee | Đăng nhập, tạo/sửa/hủy Ticket NEW, xem yêu cầu của mình, bổ sung, phản hồi, xác nhận đóng/mở lại, đánh giá, tra cứu AI |
| Support Agent | Xem Ticket được phân công, tiếp nhận, yêu cầu bổ sung, phản hồi, ghi chú nội bộ, giải quyết, tóm tắt AI |
| Support Manager | Xem hàng đợi trong phạm vi, phân công/phân công lại/thu hồi, chuyển bộ phận, điều chỉnh ưu tiên, báo cáo, đề xuất Agent |
| Director | Báo cáo tổng hợp toàn doanh nghiệp, AI Analytics; không mặc định được xem Ticket chi tiết của người khác |
| Admin | Quản lý người dùng, phòng ban, nhóm hỗ trợ, vai trò, danh mục; không mặc định được xem Ticket nhạy cảm |

## 3. Luồng nghiệp vụ chính (UC-TICKET-01)
Tiền điều kiện: người dùng ACTIVE, JWT hợp lệ, danh mục bộ phận đang hoạt động.
1. Employee nhập tiêu đề, nội dung và phân loại. Có thể nhờ AI đề xuất và tự xác nhận.
2. Hệ thống kiểm tra danh mục, lưu Ticket NEW, sinh mã TK-xxxxxx, gửi thông báo Manager.
3. Manager kiểm tra yêu cầu, chọn Agent hợp lệ; trạng thái ASSIGNED.
4. Agent tiếp nhận; trạng thái IN_PROGRESS.
5. Nếu thiếu thông tin, chuyển WAITING_FOR_INFO; Employee bổ sung thì trở lại IN_PROGRESS.
6. Agent ghi kết quả và chuyển RESOLVED.
7. Employee xác nhận CLOSED hoặc mở lại nếu chưa giải quyết xong.
8. Employee đánh giá một lần từ 1 đến 5.
Ngoại lệ: thiếu dữ liệu hoặc sai danh mục -> từ chối; version cũ -> 409; AI không hoạt động -> nhập thủ công; không có quyền -> từ chối; tạo trùng cùng idempotency key -> trả Ticket cũ.

```mermaid
stateDiagram-v2
 [*] --> NEW
 NEW --> ASSIGNED
 NEW --> CANCELLED
 ASSIGNED --> NEW
 ASSIGNED --> IN_PROGRESS
 IN_PROGRESS --> WAITING_FOR_INFO
 WAITING_FOR_INFO --> IN_PROGRESS
 IN_PROGRESS --> RESOLVED
 RESOLVED --> IN_PROGRESS
 RESOLVED --> NEW
 RESOLVED --> CLOSED
 IN_PROGRESS --> NEW
 WAITING_FOR_INFO --> NEW
 IN_PROGRESS --> ASSIGNED
 WAITING_FOR_INFO --> ASSIGNED
 CLOSED --> [*]
 CANCELLED --> [*]
```

## 4. Business rules
- Requester lấy từ principal, không từ input. Danh mục và loại yêu cầu phải thuộc đúng phòng ban. Ưu tiên đề xuất và ưu tiên thực tế độc lập.
- Agent phải active, đúng role, là thành viên hợp lệ và được phân công. Manager thuộc nhóm hỗ trợ đúng phòng ban. Director xem số liệu tổng hợp. Admin không mặc nhiên có quyền xem chi tiết.
- Ticket có version; mutation kiểm tra trạng thái và version. Tạo Ticket có idempotency key. Ghi lịch sử và thông báo cùng nghiệp vụ.
- Ghi chú nội bộ chỉ cho người có quyền hỗ trợ; AI summary hiện chỉ dùng nội dung công khai.
- Rating chỉ sau CLOSED, mỗi Ticket một lần. Báo cáo phân biệt closedInPeriod và cohortClosed.
- AI chỉ đề xuất, luôn kiểm tra lại taxonomy, quyền và điều kiện phân công ở Backend. Không trao secret hoặc quyền thực thi nghiệp vụ cho LLM.

## 5. ERD rút gọn
```mermaid
erDiagram
 DEPARTMENTS ||--o{ USERS : contains
 USERS ||--o{ USER_ROLES : has
 ROLES ||--o{ USER_ROLES : assigned
 ROLES ||--o{ ROLE_PERMISSIONS : grants
 PERMISSIONS ||--o{ ROLE_PERMISSIONS : granted
 DEPARTMENTS ||--o{ SUPPORT_GROUPS : owns
 SUPPORT_GROUPS ||--o{ SUPPORT_GROUP_MEMBERS : has
 USERS ||--o{ SUPPORT_GROUP_MEMBERS : joins
 DEPARTMENTS ||--o{ CATEGORIES : owns
 CATEGORIES ||--o{ REQUEST_TYPES : includes
 REQUEST_TYPES ||--o{ TICKETS : classifies
 USERS ||--o{ TICKETS : requests
 TICKETS ||--o{ TICKET_COMMENTS : contains
 TICKETS ||--o{ TICKET_ASSIGNMENTS : assigned
 TICKETS ||--o{ TICKET_HISTORIES : logs
 TICKETS ||--o{ TICKET_RESOLUTIONS : resolves
 TICKETS ||--o{ TICKET_ATTACHMENTS : attaches
 TICKETS ||--o| TICKET_RATINGS : rated
 USERS ||--o{ NOTIFICATIONS : receives
```
Schema đầy đủ: database/01-schema.sql. Sử dụng `v_ticket_overview` để tổng hợp taxonomy và mã Ticket.

## 6. API nhóm nghiệp vụ
Prefix Spring Boot `/api/v1`. Auth `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/csrf`; quản trị `/users`, `/roles`, `/permissions`, `/departments`, `/support-groups`, `/categories`, `/request-types`, `/priorities`; Ticket `/tickets`, `/tickets/my`, `/tickets/assigned-to-me`, `/tickets/{id}` và endpoint thao tác assign, reassign, accept, request-info, provide-info, resolve, close, reopen, cancel, comments, attachments, rating; thông báo `/notifications`; báo cáo `/reports`; AI `/ai`. Chi tiết request xem Controller và schema FastAPI (docs local nếu chạy ngoài Docker).

## 7. Kiến trúc kỹ thuật
- Next.js, TypeScript, Ant Design, TanStack Query, Axios, Recharts.
- Spring Boot modular monolith, JdbcTemplate, Spring Security JWT, Bean Validation, transactions.
- MySQL relational schema và ràng buộc FK, unique, check. FastAPI service riêng, scikit-learn TF-IDF + Naive Bayes, rule-based priority và weighted agent recommendation, vector retrieval, RAG tùy chọn Ollama.
- Docker Compose: backend và frontend chỉ bind localhost; DB và AI internal; volume dữ liệu. Đây là kiến trúc demo, chưa triển khai production.
