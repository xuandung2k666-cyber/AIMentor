# Bảng kiểm chức năng (CHECKLIST) — AI Study Mentor

> Tổng hợp trạng thái hoàn thiện các chức năng theo mô tả qua 13 giai đoạn.
> - ✅ **Đã làm**: Hoàn thành đầy đủ, đã tích hợp vào app và biên dịch thành công.
> - ⚠️ **Làm một phần**: Đã có khung hoạt động / fallback cục bộ hoặc chờ cấu hình ngoài (`google-services.json`, `GEMINI_API_KEY`).
> - ❌ **Chưa làm**: Chưa triển khai.

| Giai đoạn | Chức năng | Trạng thái | Ghi chú |
|---|---|---|---|
| 1 | Khung app MVVM (UI - ViewModel - Repository - Data), Material 3, Bottom Bar 4 tab, đổi 4 bảng màu & Sáng/Tối | ✅ Đã làm | `AiMentorNavHost.kt`, `Theme.kt`, `SettingsScreen.kt` |
| 2 | Đăng ký / Đăng nhập (Firebase Auth + fallback cục bộ SHA-256), kiểm tra mật khẩu mạnh | ✅ Đã làm | `AuthScreen.kt`, `HybridAuthRepository.kt`, `PasswordValidator` |
| 2 | Xác thực 2 bước (2FA) | ⚠️ Làm một phần | Đã có khung giao diện và mã mẫu; nối Firebase MFA thật cần tài khoản Blaze (xem `MANUAL_STEPS.md`) |
| 3 | Thiết lập lần đầu (Cấp học, Môn học, Kiểu giải thích), lưu theo user & bỏ qua ở các lần sau | ✅ Đã làm | `OnboardingScreen.kt`, `HybridUserProfileRepository.kt` |
| 3 | Đồng bộ hồ sơ lên Cloud Firestore (`users/{uid}`) | ⚠️ Làm một phần | Code đồng bộ đã sẵn sàng, tự kích hoạt khi người dùng thêm `app/google-services.json` |
| 4 | Hỏi AI bằng chữ & ảnh (Camera có xin quyền runtime, Thư viện ảnh, nén ảnh trước khi gửi) | ✅ Đã làm | `AskAiScreen.kt`, `ImageCompressor.kt` |
| 4 | Gọi Gemini API với prompt hệ thống theo cấp học/kiểu giải thích + fallback giả lập khi thiếu key | ⚠️ Làm một phần | Code gọi Gemini REST API hoàn chỉnh; chạy thật khi điền `GEMINI_API_KEY` vào `local.properties` |
| 4 | 5 nút mở rộng câu trả lời (Đơn giản hơn, Cách khác, Tóm tắt, Lỗi thường gặp, Gợi ý tiếp theo) | ✅ Đã làm | `AskAiScreen.kt`, `AskAiViewModel.kt`, `GeminiApiClient.kt` |
| 5 | Lưu lịch sử Q&A vào Room, Tab Thư viện (tìm kiếm, bookmark, lọc môn, xem offline) | ✅ Đã làm | `AppDatabase.kt`, `QaDao.kt`, `LibraryScreen.kt` |
| 5 | Hàng đợi câu hỏi offline & tự gửi lại khi có mạng (WorkManager) | ✅ Đã làm | `RetryPendingQuestionsWorker.kt`, `RoomQaRepository.kt` |
| 5 | Nhận diện chủ đề hỏi nhiều và gợi ý ôn lại | ✅ Đã làm | Banner gợi ý trên `LibraryScreen.kt` |
| 6 | Cache câu hỏi chuẩn hóa (chữ thường, bỏ khoảng trắng thừa, bỏ dấu câu/Unicode) & so khớp tương đồng | ✅ Đã làm | `QuestionNormalizer.kt`, `GeminiAskAiRepository.kt` |
| 6 | Giới hạn lượt hỏi mỗi phút/ngày & log thống kê cache trúng/trượt trong Cài đặt | ✅ Đã làm | `RateLimiter.kt`, `CacheLogDao.kt`, `SettingsScreen.kt` |
| 7 | Tab Luyện tập: AI tạo quiz (Trắc nghiệm, Trả lời ngắn, Điền chỗ trống) từ lịch sử đã hỏi | ✅ Đã làm | `PracticeScreen.kt`, `PracticeViewModel.kt`, `PracticeRepository.kt` |
| 7 | Chấm điểm, phản hồi ngay từng câu & lưu kết quả vào Room | ✅ Đã làm | `QuizAnswerEvaluator`, `QuizResultDao.kt` |
| 8 | Tab Tiến độ: tổng câu hỏi, môn hỏi nhiều nhất, tỷ lệ đúng quiz, thời gian xem lại đáp án | ✅ Đã làm | `ProgressScreen.kt`, `ReviewTimeTracker.kt`, `ProgressRepository.kt` |
| 8 | Biểu đồ tiến độ bằng Compose Canvas & nhận xét học tập từ AI | ✅ Đã làm | `ProgressScreen.kt`, `GeminiApiClient.generateProgressInsight()` |
| 9 | Hệ thống XP, cấp độ 1..10, huy hiệu, mở khóa Avatar & Theme theo cấp | ✅ Đã làm | `XpCalculator.kt`, `GamificationRepository.kt`, `SettingsScreen.kt` |
| 9 | Bảng xếp hạng ẩn danh (không lộ email) | ✅ Đã làm | `ProgressScreen.kt`, `leaderboard/{uid}` trên Firestore |
| 10 | Thông báo học tập định kỳ (WorkManager + `POST_NOTIFICATIONS` runtime) với 4 công tắc trong Cài đặt | ✅ Đã làm | `NotificationHelper.kt`, 4 Worker, `NotificationRepository.kt` |
| 11 | Lọc nội dung không phù hợp/spam, mã hóa AES-256 `EncryptedSharedPreferences` | ✅ Đã làm | `ContentFilter.kt`, `SecurePrefsFactory.kt` |
| 11 | Quy tắc bảo mật Firestore (`firestore.rules`), màn hình Chính sách quyền riêng tư & Xóa dữ liệu | ✅ Đã làm | `firestore.rules`, `PrivacyPolicyScreen.kt`, `AuthRepository.deleteAccountData()` |
| 12 | Unit test (mật khẩu, chuẩn hóa cache, XP, tỷ lệ đúng quiz) | ✅ Đã làm | `PasswordValidatorTest`, `QuestionNormalizerTest`, `XpCalculatorTest`, `QuizScoreTest` |
| 12 | Compose UI test cho luồng đăng nhập và hỏi AI | ✅ Đã làm | `LoginFlowTest.kt`, `AskAiFlowTest.kt` |
| 13 | Rà soát, sửa cảnh báo deprecated, kiểm tra KDoc toàn bộ file, cập nhật `EXPLAIN.md` & `DEV_LOG.md` | ✅ Đã làm | Toàn bộ file `.kt` tuân thủ quy tắc comment tiếng Việt |
