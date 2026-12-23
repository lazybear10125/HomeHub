# Hướng dẫn sử dụng HomeHub Clean Code Skill

## 1. Vị trí Skill
- Đường dẫn chính thức: `.agents/skills/homehub-clean-code/SKILL.md`
- Tệp tích hợp cho coding agent ở root: `AGENTS.md`

## 2. Nhiệm vụ của Skill
Skill đóng vai trò "bộ quy chuẩn sống" cho dự án **HomeHub / BuildingCare**, giúp AI coding agent:
- Hiểu nhanh cấu trúc thư mục Frontend (`React/Vite`) và Backend (`Spring Boot`).
- Tuân thủ quy tắc phân lớp, naming convention, React Hook Form + Zod, `React.lazy()` code-splitting, constructor injection, RBAC `@PreAuthorize`.
- Bảo vệ các quy tắc nghiệp vụ cốt lõi: phân khu tòa nhà (`1–4 COMMERCIAL`, `5+ RESIDENTIAL`), Smart HVAC AI mô phỏng Tầng 3 + Safety Rules, bảo trì, phản ánh, tài chính.
- Tránh phát sinh mega-file, code trùng lặp, dead code hoặc lỗi lint/build.

## 3. Khi nào sử dụng
- Trước khi thêm module/trang/API mới.
- Trước khi sửa hoặc refactor code hiện có.
- Khi review PR hoặc kiểm tra chất lượng code.

## 4. Cách yêu cầu AI đọc Skill
Trong prompt giao việc cho AI coding agent, bạn có thể nhắc ngắn gọn:
> "Đọc `.agents/skills/homehub-clean-code/SKILL.md` trước khi code và chạy `npm run lint`, `npm test`, `npm run build`, `./mvnw test` sau khi hoàn thành."

Ngoài ra, tệp `AGENTS.md` ở root đã tự động yêu cầu agent đọc Skill này trước khi thực hiện thay đổi.

## 5. Quy chuẩn chính trong Skill
- **Frontend:** `npm run lint` (0 error), Prettier (`.prettierrc`), `React.lazy()` cho pages, không dùng `window.alert`/`window.confirm`, tách component dùng chung khi lặp UI (như `HvacAnomalyTable.jsx`).
- **Backend:** Controller mỏng gắn `@PreAuthorize`, Service xử lý nghiệp vụ + `@Transactional`, DTO tách biệt Entity, không lộ secret/API key, Swagger UI khóa ở production.
- **Nghiệp vụ:** Tầng 1–4 chỉ là `COMMERCIAL`, tầng 5+ là `RESIDENTIAL`, Smart HVAC AI chỉ mô phỏng tại Tầng 3 qua `HvacSafetyRulesService`.

## 6. Cách cập nhật & duy trì Skill
Khi dự án bổ sung module mới hoặc thay đổi kiến trúc (ví dụ thêm tích hợp mới, đổi thư viện UI, thay đổi phân khu/vai trò):
1. Cập nhật mục tương ứng trong `.agents/skills/homehub-clean-code/SKILL.md`.
2. Đảm bảo không giữ quy chuẩn cũ đã bị loại bỏ và chỉ ghi những rule đã kiểm chứng trên codebase thực tế.
