# SmartDesk Frontend 8.3
Full replacement for frontend 8.1–8.2. Backup your own changes before replacing. Backend unchanged; use 7.6.1+ and configured CORS localhost:3000, dev cookie Secure=false for HTTP. Copy .env.example to .env.local, npm install, npm run typecheck, npm run dev. Use localhost consistently. Login at /login with activated seed accounts. Access token in memory, refresh HttpOnly cookie, masked CSRF header from /auth/csrf. Same-tab single-flight refresh, 401 retries once, 403 not retried. Logout requires successful server response. Menus are UI-only; backend authorization remains mandatory. No password reset pages yet. Dashboard and placeholders still mock. Multiple tabs may race refresh rotation; not production-ready. No npm dependencies installed in generation environment; build not verified.

## 8.4 – Quản lý mật khẩu
Các trang /forgot-password, /reset-password, /activate-account và /change-password kết nối API giai đoạn 7.6.2. Link email dùng #token=...; token được giữ trong bộ nhớ và xóa khỏi thanh địa chỉ sau khi đọc. Nếu tải lại trang sau đó, cần mở lại link email. Đổi mật khẩu thành công xóa phiên phía client; backend chịu trách nhiệm thu hồi refresh token. SMTP cần được cấu hình trên backend, không đưa bí mật SMTP vào frontend. Chưa chạy build hoặc kiểm thử tích hợp.

## 8.5–8.6 Employee Portal
Full frontend based on 8.4. npm install, npm run dev, npm run typecheck, npm run build. Requires the existing Spring Boot APIs and activated users. Personal overview uses period counts and all-time current status separately. Ticket list filters keyword/status/department (backend 7.9 does not support priority filtering). Creation uploads files separately, so failed uploads do not roll back tickets. Retry a failed create with the same key/body while the form remains mounted; inspect existing tickets before creating again after a reload. Attachments remain PENDING until verified by a scanner. Detail page supports edit/cancel for owner NEW only; workflow, comments and rating follow in 8.7. Not integration-tested.

## Version 8.7
- Trang `/portal/tickets/[id]` sử dụng `FullTicketDetail`, giữ trang edit cũ.
- Trao đổi, tệp trực tiếp, kết quả, lịch sử, bổ sung thông tin, đóng/mở lại, đánh giá kết nối API 7.9–7.14.
- `workspace` là prop chuẩn bị cho 8.8–8.9, chưa có route workspace chi tiết. Backend là nguồn quyết định quyền.
- Personal view lọc ghi chú INTERNAL và tệp liên kết với comment không hiển thị. Với tài khoản có quyền VIEW_DEPARTMENT, timeline cá nhân tạm ẩn do API lịch sử chưa phân biệt ngữ cảnh cá nhân/hỗ trợ. Không coi việc lọc frontend là bảo mật.
- GET rating 404 được coi là chưa có đánh giá sau khi đã tải Ticket hợp lệ; POST vẫn kiểm tra quyền.
- Tệp tải lên trực tiếp vào Ticket, chưa hỗ trợ gắn tệp vào comment/resolution từ UI. Không có quét mã độc tự động.
- Chạy npm install, npm run typecheck, npm run build, npm run dev. Kiểm thử với Backend/MySQL thật.

## 8.8–8.9 Workspace
Full frontend replacement, back up local edits first. Run npm install, npm run typecheck, npm run build, npm run dev. Keep .env.local pointing to http://localhost:8080/api/v1. Requires backend 7.9–7.15. Manager uses /workspace/dashboard and /workspace/tickets; Agent uses /workspace/my-work and /workspace/tickets. Agent scope is assigned tickets only, per actual TicketService. Assigned-to-me endpoint only supports page/size and returns a reduced row, so filtering is available in queue instead. Transfer requires catalog read permissions (seed EMPLOYEE role provides TICKET_CREATE), target manager and active catalog. IDs displayed for assignments because API does not return names. Candidate counts are backend counts including RESOLVED but not CLOSED/CANCELLED. UI permissions are advisory; backend checks active membership. No npm dependency install or runtime integration verified in authoring environment. Test employee create -> manager assign -> agent accept/request-info -> employee provide-info -> agent resolve -> employee close/rate; test reassign, unassign, transfer, priority, stale version and cross-department denial. Admin and notifications/report pages still incomplete.

## 8.13–8.14
Xem README-8.13-8.14.md để chạy bộ Playwright và checklist nghiệm thu. Bản này chưa được xác nhận build hoặc chạy tích hợp.
