# SmartDesk v1.0 — AI-powered Internal Helpdesk

Portfolio project: quản lý yêu cầu hỗ trợ nội bộ doanh nghiệp, từ tạo yêu cầu, phân công, xử lý, phản hồi đến đánh giá và báo cáo. Phiên bản demo localhost; không phải hệ thống production đã nghiệm thu.

## Chạy trên Windows bằng Docker Desktop

1. Cài Docker Desktop, bật WSL 2 theo hướng dẫn cài đặt nếu được yêu cầu. Mở Docker Desktop và đợi Engine sẵn sàng. Cần internet để tải image và dependency lần đầu.
2. Giải nén toàn bộ thư mục `SmartDesk-v1.0` vào ổ đĩa, ví dụ `D:\SmartDesk-v1.0`. Không cần ghép mã nguồn từ các ZIP cũ.
3. Chạy `Start-SmartDesk.cmd` (hoặc mở PowerShell tại thư mục gốc và chạy `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\Start-SmartDesk.ps1`). Script tạo `.env` nếu chưa có, sinh mật khẩu ngẫu nhiên, build và khởi động các container.
4. Khi thành công, mở http://localhost:3000/login. Mật khẩu ban đầu được in ở terminal và lưu dưới `DEV_PASSWORD` trong `.env` (chỉ trên máy local).
5. Dừng bằng `Stop-SmartDesk.cmd` hoặc `docker compose stop`. Dữ liệu được giữ lại.

Script không ghi đè `.env` đang có. Tài khoản seed chỉ được kích hoạt nếu DEV_INIT_ACCOUNTS=true, đang PENDING, không có password hash, profile dev. Nếu đã đổi mật khẩu, dùng mật khẩu mới. Không commit `.env`. Nếu port 3000/8080 bị chiếm, dừng ứng dụng đang sử dụng port trước khi chạy.

## Tài khoản demo

Cùng mật khẩu ban đầu do script tạo. Mỗi tài khoản có vai trò EMPLOYEE kèm vai trò nghiệp vụ tương ứng, trừ Employee chỉ có EMPLOYEE.

| Email | Vai trò | Màn hình |
|---|---|---|
| employee@smartdesk.example | Employee | /portal |
| manager@smartdesk.example | IT Manager | /workspace/dashboard |
| agent@smartdesk.example | IT Agent (ID 2) | /workspace/my-work |
| agent2@smartdesk.example | IT Agent (ID 6) | /workspace/my-work |
| director@smartdesk.example | Director | /reports |
| admin@smartdesk.example | Administrator | /admin/users |
| hr-manager@smartdesk.example / hr-agent@smartdesk.example | HR | Workspace |
| fin-manager@smartdesk.example / fin-agent@smartdesk.example | Finance | Workspace |
| admin-manager@smartdesk.example / admin-agent@smartdesk.example | Hành chính | Workspace |

MySQL mới được khởi tạo với 5 phòng ban, 15 loại yêu cầu, 12 tài khoản, 20 Ticket và dữ liệu nhận xét/đánh giá minh họa. Dữ liệu chỉ tạo khi volume MySQL mới được khởi tạo. Không xóa volume nếu cần giữ dữ liệu.

## Demo phỏng vấn trong 5–7 phút

- Employee: vào Trợ lý AI, hỏi `lỗi kết nối wifi internet`, xem nguồn tài liệu; tạo Ticket với tiêu đề `wifi mất mạng`, nội dung `Xin hỗ trợ.`; phân loại bằng AI, áp dụng nếu đề xuất hợp lệ. Chọn mức ảnh hưởng, khẩn cấp và ưu tiên đề xuất rồi gửi Ticket.
- Manager: mở Hàng đợi hỗ trợ, tìm mã vừa tạo, chọn Phân công → Đề xuất Agent → chọn một ứng viên hợp lệ và xác nhận. AI không tự phân công.
- Agent được chọn: mở Công việc của tôi, tiếp nhận, tóm tắt Ticket; yêu cầu bổ sung hoặc ghi kết quả giải quyết.
- Employee: bổ sung nếu được yêu cầu, xác nhận đóng Ticket và đánh giá.
- Director: xem báo cáo, chọn khoảng ngày có dữ liệu mẫu và chạy AI Analytics.
- Admin: xem danh mục và nhóm hỗ trợ, giải thích RBAC.

Đăng xuất giữa các vai trò hoặc dùng các browser profile riêng. Không dùng các tab cùng phiên cookie để giả lập nhiều vai trò.

## Kiến trúc

Next.js (3000) → Spring Boot (8080) → MySQL (3306, internal); Spring Boot → FastAPI (8000, internal) → local vector search / Ollama optional. AI Service nhận dữ liệu đã kiểm tra quyền, không trực tiếp truy cập DB nghiệp vụ. Chi tiết tại `docs/PRODUCT.md` và `docs/INTERVIEW.md`.

## Lệnh hữu ích

```powershell
docker compose ps
docker compose logs --tail=100 backend
docker compose logs --tail=100 frontend
docker compose logs --tail=100 ai-service
docker compose config --quiet
docker compose stop
```

Nếu startup lỗi, giữ nguyên log và dữ liệu; xem service tương ứng. Không dùng `docker compose down -v` trừ khi chắc chắn muốn xóa toàn bộ dữ liệu demo, file đính kèm và model Ollama đã tải.

## Chạy local không dùng Docker cho ứng dụng (cần MySQL, Java 21, Maven 3.9, Node 22, Python 3.13)

- Tạo database trống, chạy lần lượt `database/01-schema.sql`, `02-seed.sql`, `03-demo.sql` bằng MySQL admin. Tạo user DB có quyền trên smartdesk_db. Không chạy lại seed trên database đã có dữ liệu.
- Sinh `JWT_SECRET` base64 32 byte và `AI_SERVICE_TOKEN` ngẫu nhiên >=32 ký tự. Dùng cùng AI_SERVICE_TOKEN ở hai terminal.
- AI: `cd ai-service`, `py -3.13 -m venv .venv`, `.\.venv\Scripts\python.exe -m pip install -r requirements.txt`, đặt `$env:AI_SERVICE_TOKEN` và chạy `.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000`.
- Java: `cd backend`, đặt DB_USERNAME, DB_PASSWORD, JWT_SECRET, AI_SERVICE_TOKEN, SPRING_PROFILES_ACTIVE=dev, DEV_INIT_ACCOUNTS=true, DEV_PASSWORD (12+ ký tự, tối đa 72 byte). Chạy `mvn spring-boot:run`. Không có Maven Wrapper, dùng Maven đã cài hoặc Docker.
- Web: `cd frontend`, `npm install`, cấu hình `.env.local` với `NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1`, `NEXT_PUBLIC_DEMO_MODE=true`, chạy `npm run dev`.

## AI local và Ollama tùy chọn

Mặc định dùng Naive Bayes đã train, rule-based recommendation, hashing vector retrieval và extractive chat/summary. Không cần API trả phí. Extractive không phải sinh câu trả lời bằng LLM. Để bật Ollama xem `deployment/README.md`: chạy `docker compose --profile llm up -d ollama`, tải `qwen2.5:3b`, đổi `AI_CHAT_MODE=ollama`, `AI_SUMMARY_MODE=ollama` trong .env, chạy `docker compose up -d --force-recreate ai-service`. Mặc định CPU. Semantic Embedding + Qdrant là cấu hình tùy chọn khi chạy Python ngoài Docker, không có Qdrant server container.

## Giới hạn v1.0 và tình trạng kiểm tra

- Đã tổng hợp project Java đầy đủ (không còn bản vá rời), kiểm tra parse cú pháp Java/TS, YAML và 93 Pytest của AI. Chưa chạy Maven compile, Next build, Docker build hoặc E2E do môi trường không có Maven/Docker và không truy cập được kho dependency. Bản này được thiết kế để chạy, chưa xác nhận khởi động toàn stack. Đây là bước cần làm trên máy có internet trước buổi phỏng vấn.
- Dữ liệu huấn luyện và tài liệu là tổng hợp/mẫu; không tuyên bố accuracy trên dữ liệu doanh nghiệp. Ollama thực tế, Qdrant và semantic model chưa được kiểm thử thực tế.
- Chưa tích hợp SMTP mặc định: đăng nhập bằng tài khoản demo, đổi mật khẩu khả dụng; kích hoạt/khôi phục email cần cấu hình MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD. Không có chức năng kích hoạt thủ công trên UI.
- Attachment upload kiểm tra định dạng nhưng chưa có antivirus; tải về chỉ cho tệp CLEAN. Không tự đánh dấu CLEAN khi chưa quét. Chưa có quản lý kho tri thức CRUD qua UI, feedback AI lâu dài, SLA nâng cao, production TLS, rate limit phân tán, kiểm toán bảo mật đầy đủ.
- Role hệ thống được bảo vệ trong Admin; tạo vai trò tùy chỉnh được nhưng quyền nghiệp vụ còn ràng buộc vai trò chuẩn. Một số danh sách admin dùng phân trang/lọc client. Chưa stress-test cạnh tranh khi thay đổi quyền và phân công.
- `docs/INTERVIEW.md` chứa kịch bản giới thiệu, điểm kỹ thuật và giới hạn cần nói rõ khi phỏng vấn. Không cần chạy bộ test để sử dụng demo.
