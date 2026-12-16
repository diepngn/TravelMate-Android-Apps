# AGENTS.md — Quy chuẩn Phát triển Toàn hệ thống TravelMate (App, Web & Backend)

Repository này (`diepnguyen5947-prog/TravelMate-Android-Apps`) tập hợp đầy đủ 4 phân hệ chính thức của TravelMate:
- `travelmate/` — Backend Spring Boot, REST API v1, Java RMI, Partner Web & Admin Web (Thymeleaf).
- `travelmate-web/` — Customer Web Frontend (React + Vite).
- `travelmate-android/` — Ứng dụng Khách hàng Android (Kotlin + Jetpack Compose + module `com.travelmate.arnav` độc lập).
- `travelmate-partner/` — Ứng dụng Đối tác Android (Kotlin + Jetpack Compose).

---

## Quy tắc UI/UX bắt buộc — Áp dụng cho toàn bộ TravelMate
Áp dụng nhất quán trên **Customer App**, **Partner App**, **Customer Web** và **Admin Web** (phù hợp với đặc điểm từng nền tảng):

1. **Hạn chế chữ**: Màn hình chính và card tóm tắt chỉ giữ thông tin cốt lõi; không đưa đoạn văn dài vào card; dùng **Progressive Disclosure** (Accordion, Bottom Sheet/Drawer, Modal, Detail page); không lặp lại thông tin và không xóa dữ liệu nghiệp vụ do Admin nhập.
2. **Không dùng dấu chấm đầu dòng trong giao diện sản phẩm**: Không bắt đầu chuỗi `Text` UI bằng ký tự bullet (`•`, `*`, `- `); không ghép nhiều dữ liệu rời rạc thành một dòng dài; thay bằng icon, Timeline, Divider hoặc hàng Label–Value (giữ nguyên nội dung văn bản gốc do Admin nhập).
3. **Kiểm soát xuống dòng**: Label ngắn 1 dòng, tiêu đề card tóm tắt tối đa 2 dòng; không để đơn vị tiền tệ (`đ`, `VND`) rơi xuống dòng riêng (luôn dùng non-breaking space `\u00A0đ` trên Mobile hoặc giữ liền cụm tiền tệ trên Web); không ghép giá người lớn và trẻ em trên cùng một hàng; dùng `maxLines` + `TextOverflow.Ellipsis` hợp lý, tôn trọng responsive (`320dp`/mobile) và cỡ chữ trợ năng, không bóp font quá nhỏ.
4. **Đồng nhất kích thước**: Nhóm Badge, Chip, Button, Filter, Category, Card phải thống nhất chiều cao, padding, font size, border radius, căn lề và khoảng cách.
5. **Không tạo giao diện rườm rà**: Tránh lồng nhiều Card trong Card, nhiều viền/màu nền thừa, khoảng trắng dư thừa (tránh double inset/`statusBarPadding`) hoặc shadow quá nặng.
6. **Phân cấp thị giác**: Tuân thủ `Hình ảnh -> Tiêu đề -> Thông tin chính -> Giá -> Thao tác`.
7. **Clean Code & Design System thống nhất**:
   - Giữ tách biệt module AR (`com.travelmate.arnav` có `0` import từ `com.travelmate.android`).
   - Không giữ code UI cũ, import/state/callback thừa hay tạo component trùng chức năng (`V1/V2/V3`); tách logic thuần sang `*Policy` để kiểm thử JUnit độc lập trên Mobile.
   - **Customer & Partner Apps / Customer Web**: dùng nhất quán hệ màu `#168BFF` (`TmHeroBlue`), `#086BB8` (`TmPrimaryButton`), `#0F3D75` (`TmNavy`), `#EAF4FF` (`TmIceBlue`), `#F5F7FA` (`TmPageBg`), `#FFFFFF`, `#142438`, `#64748B`, `#E2E8F0`, `#C76508` (`TmPrice`), `#168447` (`TmSuccess`), `#DC2626` (`TmError`).
   - **Admin Web V2**: dùng nhất quán bảng màu `#1673C5` (Primary), `#0E7490` (Ocean), `#17324D` (Navy), `#F1F5F9` (Background), `#FFFFFF` (Surface), `#172B3D` (Text), `#15803D` (Success), `#B45309` (Warning), `#B91C1C` (Danger) và font `Geist`.
   - Luôn đồng bộ quy tắc nghiệp vụ giữa Web, Backend và App.
8. **Tách màn hình & Biểu mẫu sạch**: Không dùng Popup lớn cho danh sách chính sách, voucher hoặc gửi hỗ trợ — ưu tiên màn hình độc lập + Bottom Sheet/Drawer cho thao tác ngắn; không dùng emoji thay icon hệ thống; không cắt ngắn cảnh báo/lỗi pháp lý; cấu hình URL phát triển qua `local.properties`/`BuildConfig` (khóa `PROD_API_URL` khi release), không đưa cấu hình Server phát triển vào UI sản phẩm.
