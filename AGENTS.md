# AGENTS.md — Quy chuẩn Phát triển TravelMate Backend, Admin Web & Customer Web

Đây là workspace chính thức cho Backend Spring Boot (`travelmate`) và Frontend Web (`travelmate-web`). Workspace Android Apps chính thức đặt tại `C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps`.

## Quy tắc UI/UX bắt buộc — Áp dụng cho toàn bộ TravelMate
Áp dụng cho **Customer Web**, **Admin Web**, **Customer App** và **Partner App** (phù hợp với đặc điểm từng nền tảng):

1. **Hạn chế chữ**: Màn hình chính chỉ giữ thông tin cần thiết; không đưa đoạn văn dài vào card tóm tắt; dùng **Progressive Disclosure** (Accordion, Modal/Drawer, Detail page); không lặp thông tin và không xóa dữ liệu nghiệp vụ do Admin nhập.
2. **Không dùng dấu chấm đầu dòng trong giao diện sản phẩm**: Không bắt đầu chuỗi hiển thị UI bằng ký tự bullet; không ghép nhiều dữ liệu rời rạc thành một dòng dài; thay bằng icon, Timeline, Divider hoặc hàng Label–Value (bảo toàn nguyên văn văn bản Admin).
3. **Kiểm soát xuống dòng**: Label ngắn 1 dòng, tiêu đề card tóm tắt tối đa 2 dòng; không để đơn vị tiền tệ rơi xuống dòng riêng; không ghép giá người lớn và trẻ em trên cùng một dòng; tôn trọng responsive breakpoint và cỡ chữ trợ năng, không bóp font quá nhỏ.
4. **Đồng nhất kích thước**: Nhóm Badge, Chip, Button, Filter, Category, Card phải thống nhất chiều cao, padding, font size, border radius, căn lề và khoảng cách.
5. **Không tạo giao diện rườm rà**: Tránh lồng nhiều Card trong Card, nhiều viền/màu nền thừa, khoảng trắng dư thừa hoặc shadow quá nặng.
6. **Phân cấp thị giác**: Tuân thủ `Hình ảnh -> Tiêu đề -> Thông tin chính -> Giá -> Thao tác`.
7. **Clean Code & Design System**: Không để code UI cũ, import/state/callback thừa hay component trùng chức năng; dùng thống nhất bảng màu Design System (`#168BFF`, `#086BB8`, `#0F3D75`, `#EAF4FF`, `#F5F7FA`, `#FFFFFF`, `#142438`, `#64748B`, `#E2E8F0`, `#C76508`, `#168447`, `#DC2626`) và giữ đồng bộ quy tắc nghiệp vụ giữa Web và App.
8. **Tách màn hình & Biểu mẫu sạch**: Không dùng Popup lớn cho danh sách chính sách, voucher hoặc gửi hỗ trợ; ưu tiên màn hình độc lập + Bottom Sheet/Drawer cho thao tác ngắn; không dùng emoji thay icon hệ thống; không cắt ngắn cảnh báo lỗi và không đưa cài đặt URL/Server phát triển vào UI sản phẩm.
