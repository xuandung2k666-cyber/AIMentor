# Hướng dẫn các bước bạn cần tự thực hiện (MANUAL_STEPS)

File này liệt kê những cấu hình cần tài khoản hoặc khóa bí mật cá nhân của bạn. Hiện tại app vẫn **build và chạy được bình thường** nhờ chế độ fallback/giả lập tích hợp sẵn.

## 1. Cấu hình Gemini API Key (bắt buộc để dùng AI thật ở Giai đoạn 4+)
1. Truy cập Google AI Studio và tạo một API key cho Gemini.
2. Mở file `local.properties` ở thư mục gốc của project (file này đã được thêm vào `.gitignore` để không lộ lên Git).
3. Thêm dòng sau vào cuối file `local.properties`:
   ```properties
   GEMINI_API_KEY=your_actual_gemini_api_key_here
   ```
4. Build lại app. Cờ `BuildConfig.HAS_GEMINI_API_KEY` sẽ tự động chuyển sang `true` và app chuyển từ chế độ trả lời giả lập sang gọi Gemini API thật.

## 2. Cấu hình Firebase (`google-services.json`) (bắt buộc để dùng Auth & Firestore thật ở Giai đoạn 2+)
1. Tạo project trên Firebase Console (https://console.firebase.google.com).
2. Thêm ứng dụng Android với package name: `com.example.aimentor`.
3. Bật **Authentication -> Sign-in method -> Email/Password**.
4. Tạo **Cloud Firestore** database.
5. Tải file `google-services.json` và đặt vào thư mục `app/google-services.json` (đã được thêm vào `.gitignore`).
6. Build lại app. Gradle sẽ tự phát hiện file `app/google-services.json` và kích hoạt `BuildConfig.HAS_GOOGLE_SERVICES = true`.

## 3. Cấu hình xác thực 2 bước (2FA) với Firebase MFA thật (Giai đoạn 2)
- Hiện tại app có nút bật/tắt 2FA trong **Cài đặt** và màn hình nhập mã xác minh (`123456` ở chế độ khung mẫu).
- Để dùng 2FA thật của Firebase (SMS hoặc TOTP Authenticator):
  1. Nâng cấp project Firebase lên gói **Blaze** (Firebase Multi-Factor Auth yêu cầu gói Blaze).
  2. Trên Firebase Console -> **Authentication -> Sign-in method**, bật **Phone** hoặc **TOTP Multi-Factor Authentication**.
  3. Cập nhật `HybridAuthRepository.kt` để gọi `FirebaseAuth.getInstance().currentUser?.multiFactor?.enroll(...)` và xử lý `FirebaseAuthMultiFactorException`.

## 3. Áp dụng quy tắc bảo mật Firestore (`firestore.rules`)
- Mở **Firebase Console** → chọn project → **Firestore Database** → tab **Rules**.
- Sao chép toàn bộ nội dung file `firestore.rules` ở thư mục gốc của project này dán vào trình soạn thảo Rules rồi bấm **Publish**.
- Quy tắc này đảm bảo mỗi người dùng chỉ đọc/ghi được dữ liệu trong `users/{uid}` của chính mình và không thể ghi email lên bảng xếp hạng ẩn danh `leaderboard/{uid}`.
