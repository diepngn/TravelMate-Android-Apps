# AGENTS.md — Quy chuẩn Phát triển TravelMate Mobile (`travelmate-android` & `travelmate-partner`)

Đây là workspace chính thức duy nhất cho ứng dụng Android (`git remote`: `diepnguyen5947-prog/TravelMate-Android-Apps`).

## 1. Quy tắc UI/UX bắt buộc — Áp dụng cho toàn bộ TravelMate
Áp dụng nhất quán trên **Customer App**, **Partner App**, **Customer Web** và **Admin Web** (tùy đặc điểm từng nền tảng):

1. **Hạn chế chữ**:
   - Màn hình chính chỉ hiển thị thông tin cần thiết.
   - Không đưa đoạn văn dài vào card tóm tắt.
   - Sử dụng **Progressive Disclosure**: hiển thị thêm thông tin khi người dùng nhấn vào.
   - Ưu tiên Accordion, Bottom Sheet, Expandable Card và Detail Screen.
   - Không lặp lại nội dung đã xuất hiện; không xóa dữ liệu nghiệp vụ do Admin nhập chỉ để giảm chữ.
2. **Không dùng dấu chấm đầu dòng trong giao diện sản phẩm**:
   - Không sử dụng chuỗi `Text` bắt đầu bằng ký tự bullet (`•`, `*`, `- `).
   - Không ghép nhiều thông tin không liên quan thành một dòng dài.
   - Thay bằng icon, Timeline, Divider hoặc các hàng Label–Value.
   - Quy tắc này không áp dụng cho văn bản gốc do Admin nhập khi cần bảo toàn nguyên văn nội dung.
3. **Kiểm soát xuống dòng**:
   - Label ngắn hiển thị một dòng; tiêu đề card tóm tắt tối đa hai dòng.
   - Không để một từ hoặc đơn vị tiền tệ (`đ`, `VND`) rơi xuống dòng riêng; luôn dùng formatter chuẩn (`TourDetailPolicy.formatTourPrice` với non-breaking space `\u00A0đ`).
   - Không ghép giá người lớn và trẻ em trên cùng một hàng.
   - Dùng `maxLines` và `TextOverflow.Ellipsis` cho nội dung tóm tắt; **không** cắt giá tiền, thời hạn hoặc thông tin nghiệp vụ quan trọng; **không** giảm font quá nhỏ để cố nhét một dòng.
   - Chủ động bố trí nhiều hàng hoặc responsive wrap khi màn hình hẹp (`320dp`) hoặc tăng cỡ chữ trợ năng (`fontScale`).
4. **Đồng nhất kích thước**:
   - Các thành phần cùng nhóm (Chip, Badge, Button, Filter, Category, Departure Card) phải có chiều cao, padding, font size, border radius, căn lề và khoảng cách đồng đều.
5. **Không tạo giao diện rườm rà**:
   - Không lồng nhiều Card trong Card nếu không cần thiết.
   - Không lạm dụng đường viền, màu nền khác nhau, khoảng trắng dư thừa (tránh double `statusBarPadding`/`Scaffold`), hoặc shadow nặng.
   - Không thêm nhiều tiêu đề phụ giải thích những thông tin đã rõ.
6. **Phân cấp thị giác**:
   - Thứ tự ưu tiên chuẩn: `Hình ảnh -> Tiêu đề -> Thông tin chính -> Giá -> Thao tác`.
   - Chi tiết chỉ hiển thị khi người dùng cần hoặc mở rộng.
7. **Clean Code & Design System**:
   - Chỉ chỉnh sửa workspace chính thức này; giữ nguyên tách module AR (`com.travelmate.arnav` có `0` import từ `com.travelmate.android`).
   - Không giữ lại code UI cũ đã bị thay thế; xóa import, state, biến và callback thừa.
   - Không tạo bản sao/component trùng chức năng hoặc phiên bản `V1/V2/V3`.
   - Tách logic thuần sang `*Policy` để kiểm thử JUnit độc lập với UI.
   - Sử dụng thống nhất Design System trong `TravelMateTheme.kt`:
     - Primary `#168BFF` (`TmHeroBlue`), Primary Dark `#0F3D75` (`TmNavy`), Primary Light `#EAF4FF` (`TmIceBlue`)
     - Background `#F5F7FA` (`TmPageBg`), Surface `#FFFFFF`, Text Primary `#142438` (`TmTextPrimary`), Text Secondary `#64748B` (`TmMuted`), Border `#E2E8F0` (`TmBorder`)
     - Primary Button `#086BB8` (`TmPrimaryButton`, bảo đảm tương phản >= 4.5:1 trên nền trắng/chữ trắng), Price `#C76508` (`TmPrice`), Success `#168447` (`TmSuccess`), Error `#DC2626` (`TmError`).
8. **Chuẩn điều hướng, Popup & Trợ năng cho Tài khoản / Biểu mẫu**:
   - Không dùng Popup chứa nhiều đoạn văn dài cho chính sách, voucher hoặc form hỗ trợ — chuyển thành màn hình độc lập trong `NavHost` và dùng Modal Bottom Sheet cho chỉnh sửa ngắn từng trường.
   - Không dùng emoji thay thế icon hệ thống chuẩn; không cắt xén cảnh báo hoặc thông báo lỗi pháp lý quan trọng (`maxLines` mở đủ cho nội dung điều kiện).
   - Không hiển thị cấu hình URL/Server phát triển trong UI sản phẩm (`BuildConfig` + `local.properties` cho debug, khóa `PROD_API_URL` khi release).
