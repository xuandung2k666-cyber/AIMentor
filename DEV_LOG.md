# Nhật ký phát triển (DEV_LOG)

## Giai đoạn 1 - Khung app (Compose, MVVM, Material 3 Theme)
- **Đã làm:** Chuyển project từ XML/Fragments sang Single-Activity Jetpack Compose + Material 3; tạo cấu trúc thư mục MVVM (`data`, `repository`, `viewmodel`, `ui`); xây dựng Bottom Bar 4 tab (`Hỏi AI`, `Thư viện`, `Luyện tập`, `Tiến độ`), màn hình `Cài đặt` có đổi 4 bảng màu + Sáng/Tối, cấu hình đọc `GEMINI_API_KEY` từ `local.properties` và kiểm tra `google-services.json`.
- **Khó khăn gặp phải:** Project mặc định dùng XML Views/Fragments, `JAVA_HOME` mặc định trỏ vào JBR bị thiếu `lib/jvm.cfg`, và chưa có `google-services.json` / `GEMINI_API_KEY`.
- **Cách giải quyết:** Gỡ bỏ các file XML template cũ, cấu hình `app/build.gradle.kts` dùng Compose + BuildConfig fallback an toàn, thiết lập `JAVA_HOME` sang `jbr-21.0.11` khi chạy Gradle và ghi rõ các bước cấu hình vào `MANUAL_STEPS.md`.

## Giai đoạn 2 - Đăng ký / Đăng nhập (Firebase Auth + kiểm tra mật khẩu + 2FA)
- **Đã làm:** Tích hợp Firebase Auth + `kotlinx-coroutines-play-services`, tạo `AuthModels.kt` (có `PasswordValidator`, `EmailValidator`), `HybridAuthRepository.kt` (hỗ trợ cả Firebase Auth thật lẫn chế độ cục bộ khi chưa có `google-services.json`, giữ phiên đăng nhập, khung 2FA), `AuthViewModel.kt`, `AuthScreen.kt`, và thêm nút 2FA + Đăng xuất trong `SettingsScreen.kt`.
- **Khó khăn gặp phải:** Chưa có `app/google-services.json` nên nếu gắn cứng plugin `com.google.gms.google-services` sẽ lỗi build ngay lúc cấu hình Gradle.
- **Cách giải quyết:** Chỉ bật plugin `google-services` khi `app/google-services.json` tồn tại, dùng cờ `BuildConfig.HAS_GOOGLE_SERVICES` để tự động fallback sang chế độ đăng nhập cục bộ băm SHA-256 vẫn giữ đầy đủ validate và loading.

## Giai đoạn 3 - Thiết lập lần đầu (Cấp học, Môn học, Kiểu giải thích & Firestore)
- **Đã làm:** Tạo `UserProfileModels.kt`, `HybridUserProfileRepository.kt` (đồng bộ Cloud Firestore `users/{uid}` kèm lưu cục bộ theo user để các lần mở sau bỏ qua thiết lập), `OnboardingViewModel.kt`, `OnboardingScreen.kt`, và cho phép chỉnh sửa lại hồ sơ ngay trong `SettingsScreen.kt`.
- **Khó khăn gặp phải:** Tránh gọi `loadForUser()` lặp đi lặp lại mỗi lần Compose recomposition và giữ cấu trúc form dùng chung được cả ở Onboarding lẫn Cài đặt.
- **Cách giải quyết:** Dùng `LaunchedEffect(authenticatedUid)` trong `MainActivity.kt` để tải hồ sơ đúng một lần khi đổi user, và tách `StudyProfileFormContent` thành Composable dùng chung cho cả `OnboardingScreen` và dialog sửa trong `SettingsScreen`.

## Giai đoạn 4 - Hỏi AI (Chữ và Ảnh + Gemini API + 5 nút mở rộng)
- **Đã làm:** Thêm quyền `CAMERA` + `FileProvider` (`file_paths.xml`), tạo `ImageCompressor.kt` (giảm kích thước 1024px và nén JPEG 80%), `GeminiApiClient.kt` (gọi Gemini REST API với prompt hệ thống theo cấp học/kiểu giải thích và fallback giả lập khi thiếu key), `GeminiAskAiRepository.kt`, `AskAiViewModel.kt`, và `AskAiScreen.kt` với 5 nút mở rộng.
- **Khó khăn gặp phải:** Ảnh chụp camera có độ phân giải rất lớn dễ gây tràn RAM (`OutOfMemoryError`) khi giải mã trực tiếp và cần xin quyền runtime đúng chuẩn Android.
- **Cách giải quyết:** Đọc kích thước ảnh bằng `inJustDecodeBounds = true` trước để tính `inSampleSize` rồi mới giải mã và thu nhỏ trước khi nén Base64; dùng `ActivityResultContracts.RequestPermission` cho Camera và `PickVisualMedia` cho Thư viện ảnh.

## Giai đoạn 5 - Lịch sử, Thư viện, Offline (Room + WorkManager + Firestore)
- **Đã làm:** Thêm Room (`2.7.1`), KSP (`2.3.6`), WorkManager (`2.10.1`); tạo `AppDatabase`, `QaEntity`, `QaDao`, `Converters`, `RoomQaRepository`, `RetryPendingQuestionsWorker`, `LibraryViewModel` và hoàn thiện `LibraryScreen` (tìm kiếm, lọc môn, bookmark, xem offline, banner gợi ý môn hỏi nhiều).
- **Khó khăn gặp phải:** Phiên bản KSP 2.3.x chuyển sang đánh số độc lập (không còn dạng `<kotlin>-<ksp>`), khiến phiên bản `2.3.21-2.0.21` không tải được từ plugin repository.
- **Cách giải quyết:** Đổi phiên bản KSP sang `2.3.6` tương thích Kotlin `2.3.21`, đồng thời tách `RoomQaRepository` làm nguồn chính cục bộ để đọc/ghi offline trước rồi mới đồng bộ nền lên Cloud Firestore.

## Giai đoạn 6 - Tiết kiệm chi phí AI (Cache chuẩn hóa, Rate Limit, Thống kê)
- **Đã làm:** Hoàn thiện `QuestionNormalizer` (chuẩn hóa chữ thường, bỏ dấu câu, tính tương đồng Jaccard `>= 0.8`), bổ sung `getRecentCompletedTextByUid` vào `QaDao` và so khớp cache mờ trong `RoomQaRepository`, gắn `RateLimiter` (5 câu/phút, 50 câu/ngày) + `CacheLogDao` trong `GeminiAskAiRepository`, hiển thị badge cache trong `AskAiScreen` và thẻ thống kê Cache Hit/Miss trong `SettingsScreen`.
- **Khó khăn gặp phải:** Câu hỏi có đính kèm ảnh thường có phần chữ giống nhau (ví dụ "Giải bài này") nên nếu dùng cache chữ sẽ trả nhầm lời giải của ảnh khác.
- **Cách giải quyết:** Chỉ tra và dùng cache khi câu hỏi không đính kèm ảnh (`image == null`) và nội dung sau chuẩn hóa không rỗng.

## Giai đoạn 7 - Luyện tập (Quiz AI: trắc nghiệm, trả lời ngắn, điền chỗ trống)
- **Đã làm:** Tạo `QuizModels.kt` (gồm `QuizQuestion`, `QuizQuestionType`, `QuizAnswerEvaluator`), bổ sung `generateQuizFromHistory()` vào `GeminiApiClient` (kèm fallback mẫu 3 dạng bài), tạo `RoomPracticeRepository`, `PracticeViewModel` và hoàn thiện `PracticeScreen` (tạo đề từ câu đã hỏi, chấm điểm + phản hồi ngay sau từng câu, lưu kết quả vào Room `quiz_results`).
- **Khó khăn gặp phải:** Câu trả lời ngắn và điền chỗ trống dễ bị chấm sai oan nếu học sinh viết hoa/thường khác hoặc dư dấu cách/dấu chấm ở cuối.
- **Cách giải quyết:** Tách `QuizAnswerEvaluator.normalizeAnswer()` để chuẩn hóa chữ thường, gộp khoảng trắng và bỏ dấu câu hai đầu trước khi so khớp, đồng thời tách logic tính phần trăm để dễ viết Unit Test ở Giai đoạn 12.

## Giai đoạn 8 - Tiến độ học tập, Biểu đồ Compose & Nhận xét AI
- **Đã làm:** Tạo `ReviewTimeTracker` (lưu thời gian xem lại đáp án trong `LibraryScreen` bằng `DisposableEffect`), `ProgressModels`, `RoomProgressRepository`, `ProgressViewModel`, bổ sung `generateProgressInsight()` vào `GeminiApiClient` và xây dựng `ProgressScreen` với lưới chỉ số, biểu đồ thanh ngang bằng `Canvas` và thẻ nhận xét AI.
- **Khó khăn gặp phải:** Đo chính xác thời gian học sinh đọc lại đáp án mà không bị cộng dồn vô hạn nếu quên đóng màn hình.
- **Cách giải quyết:** Sử dụng `DisposableEffect(entity.id)` trong `QaDetailDialog` để đo khoảng thời gian từ lúc mở đến lúc đóng và giới hạn mỗi phiên tối đa 3600 giây.

## Giai đoạn 9 - XP, Cấp độ, Huy hiệu & Bảng xếp hạng ẩn danh
- **Đã làm:** Tạo `GamificationModels`, `XpCalculator` (công thức XP hỏi/xem lại/quiz, tính cấp 1..10, huy hiệu, mở khóa Avatar & Theme theo cấp), `RoomGamificationRepository` (lưu `user_xp` trong Room + đồng bộ `leaderboard/` ẩn danh lên Firestore), tích hợp cộng XP vào `AskAiRepository`, `LibraryViewModel`, `PracticeRepository`, hiển thị XP/Huy hiệu/Bảng xếp hạng trong `ProgressScreen` và đổi Biệt danh/Avatar/Theme mở khóa trong `SettingsScreen`.
- **Khó khăn gặp phải:** Đảm bảo bảng xếp hạng toàn cầu không làm lộ email cá nhân nhưng vẫn phân biệt được các người dùng khi chưa bật Firestore.
- **Cách giải quyết:** Chỉ lưu `nickname` (mặc định `Học sinh #xxxx`), `totalXp`, `level`, `avatarEmoji` lên collection `leaderboard/` và cung cấp dữ liệu mẫu ghép chung với người dùng hiện tại khi chạy chế độ offline/fallback.

## Giai đoạn 10 - Thông báo học tập (WorkManager + Notification)
- **Đã làm:** Thêm quyền `POST_NOTIFICATIONS` vào `AndroidManifest.xml`, tạo `NotificationHelper` (tạo kênh thông báo Android 8+ và kiểm tra quyền Android 13+), 4 Worker (`BookmarkReminderWorker`, `RepeatedMistakeWorker`, `MotivationWorker`, `DailySummaryWorker`), `NotificationRepository` và giao diện bật/tắt từng loại thông báo trong `SettingsScreen`.
- **Khó khăn gặp phải:** Từ Android 13 (API 33) trở lên, ứng dụng không được tự hiển thị thông báo nếu chưa xin quyền runtime `POST_NOTIFICATIONS`.
- **Cách giải quyết:** Xin quyền `POST_NOTIFICATIONS` bằng `ActivityResultContracts.RequestPermission` ngay khi người dùng bật công tắc thông báo trong Cài đặt, đồng thời kiểm tra lại `ContextCompat.checkSelfPermission` trong `NotificationHelper`.

## Giai đoạn 11 - Bảo mật và Quyền riêng tư
- **Đã làm:** Tạo `ContentFilter` (lọc từ khóa không phù hợp và spam ký tự lặp) tích hợp vào `GeminiAskAiRepository`, tạo `SecurePrefsFactory` dùng `EncryptedSharedPreferences` AES-256 cho `HybridAuthRepository` và `HybridUserProfileRepository`, viết `firestore.rules` (kèm hướng dẫn trong `MANUAL_STEPS.md`), và xây dựng `PrivacyPolicyScreen` (ghi chú GDPR/COPPA + nút Xóa dữ liệu tài khoản toàn bộ Room/Prefs/Auth).
- **Khó khăn gặp phải:** Cần đảm bảo mã hóa cục bộ hoạt động ổn định cả trên thiết bị hoặc máy ảo không hỗ trợ phần cứng Keystore chuẩn.
- **Cách giải quyết:** Bọc `EncryptedSharedPreferences.create()` trong `runCatching` ở `SecurePrefsFactory` và fallback an toàn về `MODE_PRIVATE` nếu thiết bị không hỗ trợ MasterKey.

## Giai đoạn 12 - Kiểm thử (JUnit Unit Test & Compose UI Test)
- **Đã làm:** Viết và chạy 14 Unit Test (`PasswordValidatorTest` — 5 test, `QuestionNormalizerTest` — 3 test, `XpCalculatorTest` — 3 test, `QuizScoreTest` — 2 test, `ExampleUnitTest` — 1 test) và 3 Instrumented/Compose UI Test (`LoginFlowTest` — luồng đăng nhập/chuyển tab, `AskAiFlowTest` — hiển thị câu trả lời, nút mở rộng, nhập câu hỏi và bấm "Hỏi AI", `ExampleInstrumentedTest`).
- **Khó khăn gặp phải:** Regex chuẩn hóa ban đầu `[^\w\s...]` bỏ sót một số ký tự tiếng Việt có dấu trên JVM; khi chạy Compose UI test trên `emulator-5554`, `AskAiFlowTest` và `LoginFlowTest` bị lỗi tham chiếu `AIMentorTheme` (đúng là `AiMentorTheme`) và `OutlinedTextField` cần tìm theo nhãn `"Câu hỏi học tập"` thay vì `placeholder`.
- **Cách giải quyết:** Đổi regex chuẩn hóa trong `QuestionNormalizer.normalize()` sang `[^\p{L}\p{N}\s]`; sửa tên `AiMentorTheme` và selector `onNodeWithText("Câu hỏi học tập")` trong `AskAiFlowTest.kt`. Kết quả: **14/14 Unit Test đạt** (`testDebugUnitTest`) và **3/3 UI/Instrumented Test đạt** (`connectedDebugAndroidTest` trên `Pixel_10(AVD) - 17`).

## Giai đoạn 13 - Hoàn thiện, rà soát và tài liệu bàn giao
- **Đã làm:** Rà soát toàn bộ source Kotlin đảm bảo 100% file có KDoc tiếng Việt đúng chuẩn tầng kiến trúc; sửa cảnh báo deprecated (`Icons.AutoMirrored.Filled.LibraryBooks` trong `LibraryScreen.kt`, `fallbackToDestructiveMigration(dropAllTables = true)` trong `AppDatabase.kt`); bổ sung sơ đồ luồng dữ liệu kiến trúc ở đầu `EXPLAIN.md`; xuất bảng kiểm `CHECKLIST.md` và cài đặt bản debug cuối cùng lên `emulator-5554`.
- **Khó khăn gặp phải:** Cần đảm bảo mọi cảnh báo và trạng thái kiểm thử được đồng bộ giữa mã nguồn và tài liệu bàn giao (`CHECKLIST.md`, `EXPLAIN.md`, `DEV_LOG.md`).
- **Cách giải quyết:** Xác minh lại từng hạng mục trên code thực tế và chạy lại đầy đủ `testDebugUnitTest`, `connectedDebugAndroidTest` và `installDebug` trước khi chốt bàn giao.
