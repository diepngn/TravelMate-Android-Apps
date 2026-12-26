# Nguồn gốc & Quyền phân phối Hình ảnh Mẫu (`storage/public/*/demo/`)

Toàn bộ `137` tệp ảnh duy nhất (đã chống trùng bằng SHA-256 từ `367` tệp gốc trong đồ án) được phân phối nội bộ cùng repository **TravelMate** phục vụ học tập và bảo vệ đồ án chuyên ngành tại HUTECH:

| Thư mục trong `storage/public/` | Số ảnh duy nhất | Ghi chú nguồn & sử dụng |
| :--- | :---: | :--- |
| `accommodations/demo/` | 31 | Ảnh cơ sở lưu trú mẫu nội bộ của dự án TravelMate (đã chuẩn hóa tên ASCII) |
| `rooms/demo/` | 28 | Ảnh hạng phòng mẫu nội bộ của dự án TravelMate |
| `destinations/demo/` | 26 | Ảnh điểm đến các vùng miền Việt Nam phục vụ trang chủ & cẩm nang |
| `travel-posts/demo/` | 25 | Ảnh minh họa bài viết cẩm nang & tour du lịch nội bộ |
| `amenities/demo/` | 20 | Ảnh tiện ích mẫu dùng chung cho các loại hình cơ sở lưu trú |
| `banners/demo/` | 4 | Ảnh banner trang chủ, trang hỗ trợ, voucher & tour |
| `vouchers/demo/` | 3 | Ảnh minh họa 3 voucher hệ thống (`SUMMER10`, `WELCOME50`, `TRAVEL15`) |
| `tours/demo/` | 0 | Tour hiện tái sử dụng chung ảnh đã khử trùng trong `travel-posts/demo/` và `destinations/demo/` |

- **Không sử dụng hotlink ảnh bên ngoài** trong MySQL hoặc UI để tránh chết link khi demo/bảo vệ.
- Toàn bộ URL tham khảo bài viết trên `vietnam.travel` chỉ là liên kết nguồn tham khảo văn bản (`source_url`), không phải tệp ảnh hotlink.
- Thư mục `storage/private/` (`avatars/`, `partner-documents/`, `attachments/`) chỉ chứa dữ liệu phát sinh lúc chạy và được loại trừ khỏi Git hoàn toàn.
- Tài liệu nguồn ảnh gốc của bộ lưu trú được lưu kèm tại `storage/IMAGE_SOURCES.md` và `storage/downloaded-image-sources.generated.json`.
