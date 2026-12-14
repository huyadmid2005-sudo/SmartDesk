# SmartDesk 8.13–8.14
Bản nâng cấp đầy đủ từ 8.11–8.12. Responsive CSS, điều hướng có aria-current và bộ test Playwright.

## Chạy
Node 22, npm install, npm run typecheck, npm run build, npm run dev. Giữ .env.local từ bản trước. Khởi động Spring Boot và MySQL trước khi test. Không chạy trên DB production.

## Kiểm thử
`npx playwright install chromium`
PowerShell: `$env:E2E_PASSWORD='mat-khau-test-da-thiet-lap'` (hoặc E2E_EMPLOYEE_PASSWORD, E2E_AGENT_PASSWORD, E2E_MANAGER_PASSWORD, E2E_DIRECTOR_PASSWORD, E2E_ADMIN_PASSWORD). Không commit mật khẩu.
`npm run test:e2e -- tests/smoke.spec.ts`
`$env:E2E_ALLOW_WRITE='true'` chỉ trên DB test có seed chuẩn (IT=1, category=3, type=5, Agent=2, Manager=3).
`npm run test:e2e -- tests/workflow.spec.ts`
`npm run test:e2e:report`
API workflow tạo Ticket thật và giữ lịch sử, không tự xóa. Mỗi lần chạy tạo Ticket mới. Dùng database test riêng và backup trước. Test không có mật khẩu sẽ skip các trường hợp cần đăng nhập; không coi skip là pass. E2E_WEB_URL/E2E_API_URL có thể cấu hình nếu dùng cổng khác. Không bật trace/video để tránh lưu thông tin xác thực.

## Giới hạn
Chưa cài dependencies hoặc chạy browser/backend trong môi trường tạo ZIP. Chỉ kiểm tra cú pháp TS và ZIP. Các API quản trị ở README-8.10 vẫn cần đối chiếu; quét mã độc và kiểm thử đồng thời chưa hoàn thiện. Test UI smoke và API workflow không thay thế kiểm thử toàn bộ UI đa vai trò, hiệu năng, accessibility hoặc pentest.
