# Kiểm thử E2E Toàn hệ thống

Bộ kiểm thử End-to-End (Đặt phòng, Đặt Tour & Combo, Chính sách giá trẻ em dưới 16 tuổi, VNPAY Sandbox, Google OAuth2) được thực thi qua JUnit Integration Suite tại `travelmate/src/test/java/com/travelmate/`:

```powershell
cd ..\..\travelmate
.\mvnw.cmd "-Dtest=CustomerWebTourSyncIntegrationTest,GoogleOAuthLoginIntegrationTest" test
```
