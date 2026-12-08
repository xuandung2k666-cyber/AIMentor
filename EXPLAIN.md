# Giải thích kiến trúc & từng giai đoạn (EXPLAIN)

> File này giúp bạn hiểu rõ luồng chạy, vai trò từng file, lý do chọn thư viện và trả lời các câu hỏi phản biện của giảng viên.

---

## Tổng quan kiến trúc — AI Study Mentor

Ứng dụng tuân thủ chặt chẽ kiến trúc **MVVM (Model - View - ViewModel)** kết hợp nguyên tắc **Single Source of Truth (Room-first)** và tách biệt rõ 4 tầng để dễ kiểm thử, bảo trì và giải thích với giảng viên:

### Sơ đồ luồng dữ liệu

```text
UI (Jetpack Compose Screens: AuthScreen, AskAiScreen, LibraryScreen, PracticeScreen, ProgressScreen, SettingsScreen)
  │  ▲  - Gửi sự kiện người dùng qua callback (onSubmitQuestion, onToggleBookmark, ...)
  ▼  │  - Lắng nghe StateFlow bằng collectAsStateWithLifecycle()
ViewModel (AndroidViewModel + StateFlow: AuthViewModel, AskAiViewModel, LibraryViewModel, PracticeViewModel, ProgressViewModel, MainViewModel)
  │  ▲  - Xử lý logic màn hình, coroutine viewModelScope, giữ state khi xoay màn hình
  ▼  │  - Trả về dữ liệu bất đồng bộ qua suspend functions / Flow
Repository (Interface + Impl: AskAiRepository, QaRepository, PracticeRepository, ProgressRepository, GamificationRepository, AuthRepository, UserProfileRepository, NotificationRepository)
  │  ▲  - Điều phối nguồn dữ liệu: kiểm tra ContentFilter, Cache, RateLimiter trước khi gọi mạng
  ▼  │  - Đồng bộ cục bộ (Room/EncryptedPrefs) trước, sao lưu đám mây (Firestore) ở nền
Data Sources
  ├── Room (SQLite local — AppDatabase): QaDao, QuizResultDao, CacheLogDao, UserXpDao (nguồn dữ liệu chính, chạy offline)
  ├── EncryptedSharedPreferences (SecurePrefsFactory): lưu phiên đăng nhập, hồ sơ học tập, cài đặt thông báo
  ├── WorkManager: RetryPendingQuestionsWorker (gửi lại câu hỏi offline) + 4 Worker thông báo học tập
  ├── Firebase Auth & Cloud Firestore: xác thực tài khoản, sao lưu users/{uid}/qa, leaderboard/{uid} ẩn danh
  └── Gemini REST API (GeminiApiClient): gọi generateContent (chữ + ảnh nén Base64, tạo quiz, nhận xét tiến độ)
```

---

## Giai đoạn 1: Khung app (Navigation Compose, MVVM, Material 3)

### 1. Luồng hoạt động của chức năng
1. Người dùng mở app -> Android khởi chạy `MainActivity.onCreate()`.
2. `MainActivity` lấy `MainViewModel` qua `viewModel()`, lắng nghe `themeConfig` (`StateFlow<ThemeConfig>`) bằng `collectAsStateWithLifecycle()`.
3. `AiMentorTheme(themeConfig)` tính toán `ColorScheme` tương ứng (Indigo/Ocean/Forest/Sunset + Sáng/Tối) rồi truyền vào `AiMentorAppShell`.
4. Khi người dùng bấm một tab trên `NavigationBar` (Bottom Bar): `navController.navigate(tab.route)` chuyển màn hình trong `NavHost`, giữ lại trạng thái cuộn (`saveState`/`restoreState`).
5. Khi người dùng bấm icon bánh răng trên `TopAppBar`: `navController.navigate("settings")` mở `SettingsScreen` và ẩn Bottom Bar.
6. Khi người dùng chọn bảng màu hoặc chế độ Sáng/Tối trong `SettingsScreen`: callback gọi `MainViewModel.onSelectThemeStyle()` / `onSelectDarkMode()` -> `LocalSettingsRepository` ghi vào `SharedPreferences` và cập nhật `_themeConfig` -> `MainActivity` tự vẽ lại toàn bộ app theo theme mới.

### 2. Các file chính và vai trò
- `app/src/main/java/com/example/aimentor/data/local/AppConfig.kt` *(Data)*: Đọc cờ cấu hình `GEMINI_API_KEY` và `google-services.json` từ `BuildConfig`.
- `app/src/main/java/com/example/aimentor/data/model/ThemeConfig.kt` *(Data/Model)*: Định nghĩa `AppThemeStyle`, `DarkModeOption`, `ThemeConfig`.
- `app/src/main/java/com/example/aimentor/repository/SettingsRepository.kt` *(Repository)*: Lưu và phát `Flow<ThemeConfig>` từ `SharedPreferences`.
- `app/src/main/java/com/example/aimentor/viewmodel/MainViewModel.kt` *(ViewModel)*: Giữ `StateFlow<ThemeConfig>` sống qua các lần xoay màn hình.
- `app/src/main/java/com/example/aimentor/ui/theme/` *(UI/Theme)*: `Color.kt`, `Type.kt`, `Theme.kt` định nghĩa giao diện Material 3 hỗ trợ đổi theme động.
- `app/src/main/java/com/example/aimentor/ui/navigation/` *(UI/Navigation)*: `AppDestination.kt` và `AiMentorNavHost.kt` dựng khung Scaffold + Bottom Bar 4 tab + TopAppBar + Cài đặt.
- `app/src/main/java/com/example/aimentor/ui/screens/` *(UI/Screens)*: Các màn hình `AskAiScreen`, `LibraryScreen`, `PracticeScreen`, `ProgressScreen`, `SettingsScreen`.
- `app/src/main/java/com/example/aimentor/MainActivity.kt` *(UI/Entry)*: Điểm vào duy nhất của app Compose.

### 3. Vì sao chọn các thư viện mới ở Giai đoạn 1
- **Jetpack Compose + Material 3 (`compose-bom`, `material3`)**: Viết UI khai báo (declarative) trực tiếp bằng Kotlin, dễ quản lý state, hỗ trợ đổi bảng màu động gọn hơn XML rất nhiều.
- **Navigation Compose (`navigation-compose`)**: Điều hướng chuẩn giữa các Composable theo mô hình Single-Activity, hỗ trợ Bottom Bar lưu trạng thái từng tab.
- **Lifecycle Runtime & ViewModel Compose (`lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`)**: Kết nối `StateFlow` với Compose an toàn theo vòng đời (`collectAsStateWithLifecycle`) để không tốn tài nguyên khi app ở nền.

### 4. Câu hỏi giảng viên có thể hỏi & gợi ý trả lời
1. **Hỏi:** *Vì sao em chọn kiến trúc MVVM và tách riêng Repository thay vì gọi `SharedPreferences` trực tiếp trong Composable?*
   **Trả lời:** Nếu gọi trực tiếp trong Composable thì UI bị dính chặt vào cách lưu dữ liệu, khó test và khi xoay màn hình dễ mất/lặp thao tác. Tách UI -> ViewModel -> Repository giúp Composable chỉ lo hiển thị, ViewModel giữ state qua lần xoay máy, còn Repository đóng gói nơi lưu trữ để sau này dễ đổi sang DataStore hay Firestore mà không phải sửa UI.
2. **Hỏi:** *`StateFlow` trong `MainViewModel` khác gì biến thông thường, và vì sao dùng `collectAsStateWithLifecycle()`?*
   **Trả lời:** Biến thường không tự báo cho Compose vẽ lại khi thay đổi. `StateFlow` luôn giữ giá trị hiện tại và tự phát thông báo mỗi khi cập nhật. Dùng `collectAsStateWithLifecycle()` giúp UI chỉ lắng nghe khi màn hình đang hiển thị (`STARTED`), tự ngưng khi app xuống nền để tiết kiệm pin.
3. **Hỏi:** *Em bảo vệ `GEMINI_API_KEY` thế nào để không bị lộ trên Git?*
   **Trả lời:** Key được lưu trong `local.properties` (đã nằm trong `.gitignore`), file `app/build.gradle.kts` đọc lúc build rồi đưa vào `BuildConfig.GEMINI_API_KEY`. Nhờ vậy mã nguồn không chứa key cứng; nếu chưa có key thì cờ `HAS_GEMINI_API_KEY` là `false` để app chạy chế độ giả lập.

---

## Giai đoạn 2: Đăng ký / Đăng nhập (Firebase Auth, kiểm tra mật khẩu mạnh, 2FA)

### 1. Luồng hoạt động của chức năng
1. Khi mở app, `MainActivity` quan sát `authViewModel.authState`.
2. Nếu chưa đăng nhập (`AuthState.Unauthenticated`), `MainActivity` chỉ hiển thị `AuthScreen` (ẩn hoàn toàn Bottom Bar và 4 tab chính).
3. Khi người dùng chọn tab **Đăng ký**, nhập email/mật khẩu/nhập lại mật khẩu và bấm **Tạo tài khoản**:
   - `AuthViewModel.onSubmitAuth()` gọi `EmailValidator` và `PasswordValidator` (`>= 8` ký tự, chữ hoa, chữ thường, số). Nếu sai, hiển thị lỗi ngay dưới ô nhập tương ứng.
   - Nếu hợp lệ, bật `isLoading = true`, chạy coroutine gọi `HybridAuthRepository.register()`.
4. Khi đăng nhập thành công (hoặc đăng ký thành công), nếu user đã bật 2FA thì `authState` chuyển sang `PendingTwoFactor` để nhập OTP; ngược lại chuyển sang `Authenticated` và vào app.
5. Trong `SettingsScreen`, người dùng có thể bật/tắt 2FA hoặc bấm **Đăng xuất** (`authViewModel.onSignOut()`) để xóa phiên và quay lại `AuthScreen`.

### 2. Các file chính và vai trò
- `data/model/AuthModels.kt` *(Data/Model)*: Chứa `AuthUser`, `AuthState`, `PasswordValidator`, `EmailValidator`.
- `repository/AuthRepository.kt` *(Repository)*: `HybridAuthRepository` gọi Firebase Auth hoặc fallback cục bộ (băm mật khẩu bằng SHA-256), ánh xạ ngoại lệ thành câu báo lỗi tiếng Việt.
- `viewmodel/AuthViewModel.kt` *(ViewModel)*: Giữ `AuthFormUiState`, kiểm tra form và gọi coroutine xác thực.
- `ui/screens/auth/AuthScreen.kt` *(UI)*: Giao diện Đăng nhập / Đăng ký / xác minh 2FA.
- `ui/screens/settings/SettingsScreen.kt` & `MainActivity.kt` *(UI)*: Thêm khu vực Tài khoản, bật/tắt 2FA, Đăng xuất và chặn màn hình chính khi chưa đăng nhập.

### 3. Vì sao chọn các thư viện mới ở Giai đoạn 2
- **Firebase Auth (`firebase-bom`, `firebase-auth`)**: Dịch vụ xác thực miễn phí, tin cậy, tự quản lý token đăng nhập an toàn mà không cần tự dựng backend.
- **Coroutines Play Services (`kotlinx-coroutines-play-services`)**: Cung cấp hàm `.await()` giúp gọi `Task` của Firebase gọn gàng trong `suspend fun` thay vì viết callback lồng nhau.

### 4. Câu hỏi giảng viên có thể hỏi & gợi ý trả lời
1. **Hỏi:** *Vì sao phải tách `PasswordValidator` ra thành object Kotlin thuần thay vì kiểm tra thẳng trong `AuthScreen`?*
   **Trả lời:** Vì tách riêng logic kiểm tra ra khỏi UI và `Context` giúp tái sử dụng và viết Unit Test bằng JUnit cực kỳ dễ ở Giai đoạn 12, đồng thời giữ Composable chỉ làm nhiệm vụ hiển thị.
2. **Hỏi:** *Khi app tắt đi mở lại, làm sao giữ được trạng thái đã đăng nhập?*
   **Trả lời:** Với Firebase Auth, SDK tự lưu token phiên trong bộ nhớ bảo mật của app và trả lại qua `firebaseAuth.currentUser` lúc khởi động (`restoreSession()`). Ở chế độ cục bộ fallback, app lưu `uid` và `email` phiên vào `SharedPreferences` và đọc lại khi mở app.
3. **Hỏi:** *Tại sao dùng `PasswordVisualTransformation()` và băm SHA-256 ở chế độ cục bộ?*
   **Trả lời:** `PasswordVisualTransformation()` che ký tự mật khẩu bằng dấu chấm trên màn hình tránh nhìn trộm; còn băm SHA-256 kèm salt giúp không bao giờ lưu mật khẩu dạng chữ thường xuống máy.

---

## Giai đoạn 3: Thiết lập lần đầu & đồng bộ Firestore

### 1. Luồng hoạt động của chức năng
1. Sau khi đăng nhập/đăng ký thành công, `MainActivity` phát hiện `authenticatedUid` thay đổi và gọi `onboardingViewModel.loadForUser(uid)` thông qua `LaunchedEffect(authenticatedUid)`.
2. `HybridUserProfileRepository.loadProfile(uid)` kiểm tra bản lưu cục bộ theo `uid` và tài liệu `users/{uid}` trên Firestore.
3. Nếu chưa có `onboardingCompleted = true`, `MainActivity` hiển thị `OnboardingScreen` cho chọn Cấp học (1 lựa chọn), Môn quan tâm (chọn nhiều), Kiểu giải thích (1 lựa chọn).
4. Khi bấm **Bắt đầu học**, `OnboardingViewModel.onSaveProfile()` lưu hồ sơ xuống máy và đồng bộ lên Firestore (`SetOptions.merge()`). Từ các lần mở app sau, `profileState` là `Completed` nên bỏ qua màn hình thiết lập.
5. Trong `SettingsScreen`, bấm **Chỉnh sửa hồ sơ học tập** sẽ mở dialog tái sử dụng `StudyProfileFormContent` để sửa và lưu lại.

### 2. Các file chính và vai trò
- `data/model/UserProfileModels.kt` *(Data/Model)*: Định nghĩa `EducationLevel`, `StudySubject`, `ExplanationStyle`, `UserStudyProfile`, `ProfileLoadState`.
- `repository/UserProfileRepository.kt` *(Repository)*: `HybridUserProfileRepository` đọc/ghi hồ sơ theo `uid` trên cục bộ + Cloud Firestore.
- `viewmodel/OnboardingViewModel.kt` *(ViewModel)*: Giữ lựa chọn đang chỉnh sửa, kiểm tra chọn ít nhất 1 môn, lưu hồ sơ.
- `ui/screens/onboarding/OnboardingScreen.kt` *(UI)*: Màn hình thiết lập lần đầu và component `StudyProfileFormContent` dùng lại trong Cài đặt.
- `ui/screens/settings/SettingsScreen.kt` & `MainActivity.kt` *(UI)*: Hiển thị/chỉnh sửa hồ sơ và điều hướng tự động bỏ qua Onboarding nếu đã hoàn tất.

### 3. Vì sao chọn thư viện mới ở Giai đoạn 3
- **Cloud Firestore (`firebase-firestore`)**: Lưu dữ liệu JSON theo từng `uid`, hỗ trợ đồng bộ đa thiết bị và chế độ offline cache sẵn có của Firebase.

### 4. Câu hỏi giảng viên có thể hỏi & gợi ý trả lời
1. **Hỏi:** *Vì sao phải dùng `LaunchedEffect(authenticatedUid)` thay vì gọi `onboardingViewModel.loadForUser()` thẳng trong `setContent`?*
   **Trả lời:** Trong Compose, hàm `@Composable` được gọi lại liên tục mỗi khi state đổi (recomposition). Nếu gọi thẳng hàm tải dữ liệu trong thân Composable, nó sẽ chạy lại hàng chục lần. `LaunchedEffect(authenticatedUid)` chỉ chạy 1 lần khi giá trị `authenticatedUid` thay đổi.
2. **Hỏi:** *Tại sao khi ghi lên Firestore lại dùng `SetOptions.merge()`?*
   **Trả lời:** Vì document `users/{uid}` về sau còn chứa thêm XP, cấp độ, huy hiệu (Giai đoạn 9). Dùng `merge()` giúp chỉ cập nhật các trường hồ sơ học tập mà không làm mất các trường khác.
3. **Hỏi:** *Nếu người dùng vừa đăng xuất rồi đăng nhập tài khoản khác trên cùng máy thì có bị lẫn hồ sơ không?*
   **Trả lời:** Không, vì dữ liệu cục bộ được lưu theo khóa riêng `profile_<uid>`, và khi đăng xuất `LaunchedEffect` gọi `resetOnSignOut()` đặt lại state trước khi tải hồ sơ của tài khoản mới.

---

## Giai đoạn 4: Hỏi AI (Chữ và Ảnh, Gemini API, 5 nút mở rộng)

### 1. Luồng hoạt động của chức năng
1. Học sinh nhập câu hỏi chữ và/hoặc chọn **Chụp ảnh** / **Chọn ảnh** trong `AskAiScreen`.
   - Nếu bấm **Chụp ảnh**, app kiểm tra quyền `CAMERA` (`RequestPermission`); nếu được cấp sẽ tạo file tạm bằng `FileProvider` rồi mở Camera hệ thống.
2. Khi có ảnh (`Uri`), `AskAiViewModel.onImageSelected()` chạy `ImageCompressor.compressUri()` trên `Dispatchers.IO` để thu nhỏ <= 1024px, nén JPEG 80% và mã hóa Base64.
3. Khi bấm **Hỏi AI**, `AskAiViewModel.onSubmitQuestion()` gọi `GeminiAskAiRepository.askQuestion()` -> `GeminiApiClient.askStudyQuestion()`.
4. `GeminiApiClient` ghép prompt hệ thống từ `UserStudyProfile` (cấp học, môn học, kiểu giải thích) và gửi tới `gemini-2.5-flash:generateContent` (truyền API key qua header `x-goog-api-key`), hoặc trả câu trả lời giả lập có cấu trúc nếu chưa có `GEMINI_API_KEY`.
5. Khi nhận `AiAnswerResult`, UI hiển thị badge Môn học, Độ khó, nội dung lời giải và 5 nút mở rộng (`Giải thích đơn giản hơn`, `Cách giải khác`, `Tóm tắt khái niệm chính`, `Lỗi thường gặp`, `Câu hỏi gợi ý tiếp theo`). Bấm nút nào sẽ gọi `onRequestFollowUp()` tạo thêm phần đó và lưu vào `followUpOutputs` để không gọi lại nếu đã có.

### 2. Các file chính và vai trò
- `data/local/ImageCompressor.kt` *(Data/Local)*: Tạo `Uri` bằng `FileProvider` và nén ảnh an toàn không tràn RAM.
- `data/remote/GeminiApiClient.kt` *(Data/Remote)*: Gửi HTTP POST tới Gemini REST API, parse JSON có cấu trúc và xử lý lỗi mạng/HTTP.
- `data/model/AskAiModels.kt` *(Data/Model)*: Định nghĩa `AiAnswerResult`, `FollowUpAction`, `CompressedImagePayload`.
- `repository/AskAiRepository.kt` *(Repository)*: Kiểm tra kết nối mạng trước khi gọi `GeminiApiClient`.
- `viewmodel/AskAiViewModel.kt` *(ViewModel)*: Quản lý state nhập liệu, nén ảnh, loading và các nút mở rộng.
- `ui/screens/ask/AskAiScreen.kt` *(UI)*: Giao diện hỏi đáp đa phương tiện và hiển thị lời giải.

### 3. Vì sao không dùng thêm SDK bên thứ 3 mà gọi REST API bằng `HttpURLConnection`
- `HttpURLConnection` có sẵn trong JDK/Android, không phát sinh xung đột phiên bản thư viện, dễ kiểm soát timeout (`connectTimeout`/`readTimeout`), truyền header `x-goog-api-key` bảo mật và gửi ảnh JPEG Base64 trực tiếp theo chuẩn `inline_data` của Gemini API.

### 4. Câu hỏi giảng viên có thể hỏi & gợi ý trả lời
1. **Hỏi:** *Tại sao phải đọc `inJustDecodeBounds = true` trước khi giải mã ảnh trong `ImageCompressor`?*
   **Trả lời:** Vì ảnh chụp 12MP–48MP nếu giải mã thẳng toàn bộ pixel vào RAM có thể chiếm vài chục MB và gây `OutOfMemoryError`. Đặt `inJustDecodeBounds = true` chỉ đọc chiều rộng/cao của ảnh (tốn gần như 0 RAM) để tính tỷ lệ thu nhỏ `inSampleSize` trước khi decode thật.
2. **Hỏi:** *Vì sao không gắn API key thẳng lên URL `?key=...` mà đặt trong HTTP header?*
   **Trả lời:** Đặt key trong header `x-goog-api-key` tránh việc URL chứa key bị ghi lại trong log mạng, log proxy hay crash report.
3. **Hỏi:** *Nếu chưa có `GEMINI_API_KEY` thì app có lỗi không?*
   **Trả lời:** Không, `AppConfig.hasGeminiApiKey` là `false` nên `GeminiApiClient` tự tạo câu trả lời giả lập đúng cấu trúc JSON để vẫn kiểm thử được toàn bộ giao diện và 5 nút mở rộng.


---

## Giai đoạn 5: Lịch sử, Thư viện & Offline (Room + WorkManager + Firestore)

### Luồng hoạt động
1. Khi học sinh bấm gửi câu hỏi trong `AskAiScreen`, `GeminiAskAiRepository` kiểm tra kết nối mạng:
   - Nếu có mạng và có phản hồi từ AI → tự động lưu `QaEntity` vào Room (`qa_history`) qua `RoomQaRepository`, sau đó đồng bộ lên Firestore theo `users/{uid}/qa/{id}`.
   - Nếu mất mạng (khi đã bật API key thật) → lưu `QaEntity` với cờ `isOfflinePending = true` vào Room và lập lịch `RetryPendingQuestionsWorker` qua WorkManager với ràng buộc `NetworkType.CONNECTED`.
2. Khi mở tab **Thư viện** (`LibraryScreen`), `LibraryViewModel` lắng nghe `Flow<List<QaEntity>>` từ Room nên xem lại được ngay cả khi offline, hỗ trợ tìm kiếm từ khóa, lọc theo môn, đánh dấu bookmark và gợi ý ôn lại môn hỏi nhiều nhất (`getMostFrequentSubject`).

### Các file chính
- `data/local/db/AppDatabase.kt`, `QaEntity.kt`, `QaDao.kt`, `Converters.kt`: tầng lưu trữ SQLite bằng Room.
- `data/local/workers/RetryPendingQuestionsWorker.kt`: `CoroutineWorker` tự động gửi lại câu hỏi đang chờ khi có Internet.
- `repository/QaRepository.kt`: điều phối Room cục bộ và đồng bộ Cloud Firestore.
- `viewmodel/LibraryViewModel.kt`, `ui/screens/library/LibraryScreen.kt`: tìm kiếm, lọc môn, bookmark và xem chi tiết offline.

### Thư viện mới thêm vào
- **Room (`androidx.room`) + KSP (`com.google.devtools.ksp`)**: bọc SQLite thành các đối tượng Kotlin an toàn kiểu dữ liệu, kiểm tra câu lệnh SQL ngay lúc biên dịch và hỗ trợ `Flow` tự cập nhật UI.
- **WorkManager (`androidx.work`)**: chạy tác vụ nền có ràng buộc mạng, đảm bảo không mất câu hỏi chờ gửi ngay cả khi app bị đóng hoặc máy khởi động lại.

### Câu hỏi giảng viên có thể hỏi
1. **Vì sao dùng Room + Flow thay vì chỉ gọi Firestore trực tiếp?**
   **Trả lời:** Room lưu cục bộ ngay trên máy nên học sinh vẫn xem lại được toàn bộ lịch sử và bookmark khi không có mạng, còn `Flow` giúp giao diện tự động cập nhật ngay khi dữ liệu thay đổi mà không cần tải lại thủ công.
2. **WorkManager đảm bảo gửi lại câu hỏi offline như thế nào nếu người dùng tắt app?**
   **Trả lời:** `RetryPendingQuestionsWorker` được đăng ký bằng `enqueueUniqueWork` với `NetworkType.CONNECTED`. Hệ điều hành Android lưu yêu cầu này lại và tự đánh thức Worker chạy nền ngay khi có mạng trở lại.
3. **Tại sao bảng `qa_history` lại có thêm cột `uid` và `question_normalized`?**
   **Trả lời:** Cột `uid` giúp tách biệt dữ liệu giữa các tài khoản đăng nhập trên cùng một thiết bị; cột `question_normalized` phục vụ tra cứu cache nhanh ở Giai đoạn 6.


---

## Giai đoạn 6: Tiết kiệm chi phí AI (Cache, Rate Limit & Log thống kê)

### Luồng hoạt động
1. Trước khi gọi Gemini API, `GeminiAskAiRepository` chuẩn hóa câu hỏi chữ bằng `QuestionNormalizer.normalize()` (đổi chữ thường, bỏ dấu câu, gộp khoảng trắng thừa).
2. `RoomQaRepository.findCached()` tìm bản ghi khớp chính xác `question_normalized` trong Room; nếu chưa có thì tiếp tục so khớp độ tương đồng Jaccard (`>= 0.8`) trên 50 câu hỏi chữ gần nhất của user.
3. Nếu trúng cache (Cache Hit) → ghi vào bảng `cache_log` (`is_hit = true`) và trả ngay kết quả cũ kèm nhãn "Từ bộ nhớ đệm", không tốn chi phí gọi Gemini.
4. Nếu trượt cache (Cache Miss) → ghi `is_hit = false`, kiểm tra `RateLimiter` (tối đa 5 câu/phút và 50 câu/ngày) rồi mới gửi yêu cầu lên Gemini.
5. Trong màn hình `Cài đặt`, thẻ **Thống kê Cache & Giới hạn AI** đọc số lần trúng/trượt trong 24 giờ qua từ `CacheLogDao` và số lượt hỏi còn lại trong ngày.

### Các file chính
- `data/local/QuestionNormalizer.kt`: chuẩn hóa văn bản và tính độ tương đồng Jaccard.
- `data/local/RateLimiter.kt`: giới hạn tần suất gọi AI theo phút và theo ngày bằng `SharedPreferences`.
- `data/local/db/CacheLogEntity.kt`, `CacheLogDao.kt`: lưu nhật ký cache trúng/trượt phục vụ báo cáo.
- `ui/screens/settings/SettingsScreen.kt`: hiển thị số liệu Cache Hit/Miss, tỷ lệ tiết kiệm và lượt hỏi còn lại.

### Câu hỏi giảng viên có thể hỏi
1. **Tại sao không dùng cache cho câu hỏi có đính kèm ảnh?**
   **Trả lời:** Vì học sinh hay gửi ảnh đề bài kèm câu chữ ngắn giống nhau như "Giải giúp mình bài này", nên nếu so khớp theo chữ sẽ trả nhầm đáp án của bài khác.
2. **Độ tương đồng Jaccard hoạt động như thế nào trong `QuestionNormalizer`?**
   **Trả lời:** Tách hai câu đã chuẩn hóa thành hai tập hợp từ, lấy số từ chung chia cho tổng số từ duy nhất của cả hai câu; nếu tỷ lệ từ 0.8 (80%) trở lên thì coi là đủ giống để dùng lại kết quả cũ.
3. **RateLimiter lưu dấu thời gian như thế nào để không bị phình dữ liệu?**
   **Trả lời:** Mỗi lần đọc danh sách timestamp từ `SharedPreferences`, `RateLimiter` tự lọc bỏ toàn bộ mốc thời gian cũ hơn 24 giờ trước khi kiểm tra và lưu lại.


---

## Giai đoạn 7: Luyện tập Quiz AI

### Luồng hoạt động
1. Học sinh mở tab **Luyện tập** (`PracticeScreen`) và bấm **Tạo bài luyện tập mới**.
2. `RoomPracticeRepository` lấy tối đa 5 câu hỏi gần nhất từ `QaDao` trong Room gửi tới `GeminiApiClient.generateQuizFromHistory()`.
3. AI trả về JSON Array gồm 3 câu thuộc 3 dạng: Trắc nghiệm (`MULTIPLE_CHOICE`), Trả lời ngắn (`SHORT_ANSWER`) và Điền chỗ trống (`FILL_BLANK`) — nếu thiếu API key thì tự sinh 3 câu mẫu.
4. Với mỗi câu, học sinh chọn/nhập đáp án và bấm **Kiểm tra** → `QuizAnswerEvaluator` chấm điểm và hiển thị ngay phản hồi đúng/sai cùng giải thích.
5. Khi hoàn thành câu cuối, `PracticeViewModel` lưu `QuizResultEntity` vào bảng `quiz_results` trong Room để phục vụ thống kê Tiến độ.

### Các file chính
- `data/model/QuizModels.kt`: định nghĩa mô hình câu hỏi và bộ chấm điểm thuần túy `QuizAnswerEvaluator`.
- `data/remote/GeminiApiClient.kt`: hàm `generateQuizFromHistory` và `parseQuizJson`.
- `repository/PracticeRepository.kt`: lấy lịch sử Q&A và lưu kết quả quiz vào Room.
- `viewmodel/PracticeViewModel.kt`, `ui/screens/practice/PracticeScreen.kt`: luồng làm bài và xem lịch sử quiz.

### Câu hỏi giảng viên có thể hỏi
1. **Bài tập trong tab Luyện tập được tạo từ đâu?**
   **Trả lời:** Từ chính danh sách các câu hỏi mà học sinh đã từng hỏi trong Room (`qa_history`), giúp ôn tập đúng phần kiến thức mình còn yếu.
2. **Làm sao tránh lỗi chấm sai khi người dùng nhập dư khoảng trắng hoặc khác chữ hoa/thường?**
   **Trả lời:** `QuizAnswerEvaluator.normalizeAnswer()` chuyển toàn bộ về chữ thường, gộp khoảng trắng liên tiếp và cắt dấu câu hai đầu trước khi so sánh.
3. **Vì sao tách `QuizAnswerEvaluator` thành `object` riêng ngoài `PracticeViewModel`?**
   **Trả lời:** Vì `object` này chứa các hàm thuần túy không phụ thuộc `Context` hay Android framework, có thể chạy Unit Test JUnit trực tiếp rất nhanh.


---

## Giai đoạn 8: Tiến độ học tập & Biểu đồ

### Luồng hoạt động
1. Khi học sinh mở xem chi tiết một câu trả lời trong `LibraryScreen`, `DisposableEffect` bắt đầu đếm giờ và cộng dồn vào `ReviewTimeTracker` khi đóng dialog.
2. Khi mở tab **Tiến độ** (`ProgressScreen`), `ProgressViewModel` gọi `RoomProgressRepository.loadProgressStats()` để tổng hợp đồng thời:
   - Tổng câu hỏi và môn hỏi nhiều nhất từ `QaDao`
   - Tỷ lệ đúng trung bình từ `QuizResultDao`
   - Thời gian xem lại đáp án từ `ReviewTimeTracker`
   - Phân bổ câu hỏi theo từng môn để vẽ biểu đồ cột ngang bằng `Canvas`
   - 1-2 nhận xét cá nhân hóa do `GeminiApiClient.generateProgressInsight()` tạo.

### Các file chính
- `data/local/ReviewTimeTracker.kt`: theo dõi thời gian xem lại đáp án theo user.
- `data/model/ProgressModels.kt`: lớp dữ liệu `ProgressStats`.
- `repository/ProgressRepository.kt`: tổng hợp số liệu từ Room + SharedPreferences + Gemini.
- `viewmodel/ProgressViewModel.kt`, `ui/screens/progress/ProgressScreen.kt`: hiển thị thẻ chỉ số, biểu đồ `Canvas` và nhận xét AI.

### Câu hỏi giảng viên có thể hỏi
1. **Biểu đồ trong tab Tiến độ được vẽ bằng thư viện ngoài hay Compose thuần?**
   **Trả lời:** Vẽ trực tiếp bằng `Canvas` (`drawRoundRect`) của Jetpack Compose nên nhẹ, không cần thêm thư viện biểu đồ bên thứ ba và tự đổi màu theo Material 3 theme.
2. **Vì sao dùng `DisposableEffect` để đo thời gian xem lại đáp án?**
   **Trả lời:** `DisposableEffect` cho phép chạy `onDispose` đúng thời điểm dialog đóng lại hoặc bị hủy, đảm bảo không bị rò rỉ bộ đếm thời gian.
3. **Nếu chưa có kết nối mạng khi mở tab Tiến độ thì phần nhận xét AI xử lý ra sao?**
   **Trả lời:** `RoomProgressRepository` bọc lời gọi AI trong `runCatching`, nếu lỗi mạng sẽ tự fallback sang nhận xét tổng hợp cục bộ từ số liệu Room.


---

## Giai đoạn 9: XP & Gamification

### Luồng hoạt động
1. Học sinh được cộng XP tự động tại 3 hành động: hỏi câu mới (+10 XP trong `GeminiAskAiRepository`), xem lại đáp án đủ 3 giây trong Thư viện (+5 XP trong `LibraryViewModel`), và hoàn thành quiz (+10 XP/câu đúng trong `RoomPracticeRepository`).
2. `RoomGamificationRepository` ghi sự kiện vào bảng `user_xp` của Room và đồng bộ tổng XP + cấp độ + biệt danh ẩn danh lên Firestore `leaderboard/{uid}`.
3. `ProgressScreen` hiển thị cấp độ, thanh tiến trình XP, các huy hiệu đã mở khóa và Top 20 bảng xếp hạng ẩn danh; `SettingsScreen` cho phép đổi biệt danh, chọn Avatar đã mở khóa và mở khóa thêm bảng màu Theme theo cấp.

### Các file chính
- `data/model/GamificationModels.kt`, `XpCalculator.kt`: mô hình huy hiệu, avatar, bảng xếp hạng và công thức tính XP/Level thuần túy.
- `repository/GamificationRepository.kt`: lưu XP cục bộ và đồng bộ bảng xếp hạng ẩn danh.
- `ui/screens/progress/ProgressScreen.kt`, `SettingsScreen.kt`: hiển thị XP, huy hiệu, bảng xếp hạng và mở khóa avatar/theme.

### Câu hỏi giảng viên có thể hỏi
1. **Bảng xếp hạng toàn cầu có làm lộ email người dùng không?**
   **Trả lời:** Không. `LeaderboardEntry` và tài liệu gửi lên Firestore `leaderboard/` chỉ chứa `nickname`, `totalXp`, `level` và `avatarEmoji`, hoàn toàn tách khỏi email đăng nhập.
2. **Vì sao tách `XpCalculator` thành `object` không chứa `Context`?**
   **Trả lời:** Để công thức tính cấp độ, XP quiz và điều kiện mở khóa huy hiệu/theme là các hàm thuần túy, dễ kiểm thử độc lập bằng JUnit ở Giai đoạn 12.
3. **Học sinh mở khóa thêm Avatar và Theme bằng cách nào?**
   **Trả lời:** Tích lũy XP qua việc hỏi AI, xem lại bài và làm quiz; mỗi 100 XP sẽ tăng 1 cấp để tự động mở khóa Avatar và bảng màu mới trong Cài đặt.


---

## Giai đoạn 10: Thông báo học tập với WorkManager

### Luồng hoạt động
1. Trong `SettingsScreen`, học sinh có thể bật/tắt độc lập 4 loại thông báo: nhắc xem lại câu đã bookmark, cảnh báo lặp lỗi/chủ đề yếu, tin nhắn động viên và tóm tắt học tập hàng ngày.
2. Khi bật một loại thông báo, trên Android 13+ app xin quyền `POST_NOTIFICATIONS`, sau đó `NotificationRepository` lập lịch `PeriodicWorkRequest` (chu kỳ 24 giờ) qua `WorkManager.enqueueUniquePeriodicWork`.
3. Tới lịch hẹn, các Worker (`BookmarkReminderWorker`, `RepeatedMistakeWorker`, `MotivationWorker`, `DailySummaryWorker`) đọc dữ liệu tương ứng từ `AppDatabase` và hiển thị thông báo qua `NotificationHelper`.

### Các file chính
- `data/local/NotificationHelper.kt`: khởi tạo NotificationChannel và dựng `NotificationCompat`.
- `data/local/workers/BookmarkReminderWorker.kt`, `RepeatedMistakeWorker.kt`, `MotivationWorker.kt`, `DailySummaryWorker.kt`: 4 tác vụ nền định kỳ.
- `repository/NotificationRepository.kt`: lưu cấu hình bật/tắt và lập lịch/hủy lịch WorkManager.

### Câu hỏi giảng viên có thể hỏi
1. **Vì sao dùng `enqueueUniquePeriodicWork` thay vì `enqueue` thông thường?**
   **Trả lời:** Để mỗi loại thông báo chỉ có đúng một lịch chạy duy nhất theo tên (`workName`), tránh tạo trùng nhiều thông báo giống nhau nếu người dùng bật/tắt nhiều lần.
2. **Nếu người dùng từ chối quyền `POST_NOTIFICATIONS` trên Android 13+ thì app có bị crash không?**
   **Trả lời:** Không, `NotificationHelper.showNotification()` kiểm tra `checkSelfPermission` trước khi gọi `NotificationManagerCompat.notify()` nên không gây lỗi `SecurityException`.
3. **Các Worker có chạy khi app đã bị đóng hoàn toàn không?**
   **Trả lời:** Có, WorkManager sử dụng dịch vụ lập lịch của hệ điều hành Android nên vẫn kích hoạt Worker chạy nền và đọc dữ liệu Room bình thường.


---

## Giai đoạn 11: Bảo mật và Quyền riêng tư

### Luồng hoạt động
1. Trước khi tra cache hoặc gửi câu hỏi tới Gemini, `GeminiAskAiRepository` gọi `ContentFilter.check(question)` để chặn từ khóa không phù hợp hoặc chuỗi ký tự spam lặp lại.
2. Các `SharedPreferences` chứa thông tin tài khoản, mật khẩu băm và hồ sơ học tập được tạo qua `SecurePrefsFactory` (mã hóa AES-256 bằng `EncryptedSharedPreferences`).
3. File `firestore.rules` giới hạn quyền đọc/ghi tài liệu `users/{userId}` cho đúng chủ tài khoản và cấm ghi trường `email` vào `leaderboard/{userId}`.
4. Màn hình `PrivacyPolicyScreen` (mở từ `SettingsScreen`) trình bày chính sách GDPR/COPPA và cho phép xóa vĩnh viễn dữ liệu học tập cục bộ kèm đăng xuất.

### Các file chính
- `data/local/ContentFilter.kt`: bộ lọc nội dung spam/không phù hợp.
- `data/local/SecurePrefsFactory.kt`: khởi tạo `EncryptedSharedPreferences` AES-256.
- `firestore.rules`: quy tắc phân quyền Cloud Firestore.
- `ui/screens/settings/PrivacyPolicyScreen.kt`: màn hình chính sách quyền riêng tư và xóa tài khoản.

### Câu hỏi giảng viên có thể hỏi
1. **`EncryptedSharedPreferences` bảo vệ dữ liệu cục bộ như thế nào?**
   **Trả lời:** Toàn bộ tên khóa (AES256-SIV) và giá trị (AES256-GCM) được mã hóa bằng `MasterKey` lưu trong Android Keystore, nên người khác có đọc trực tiếp file XML cũng không thấy nội dung gốc.
2. **`firestore.rules` ngăn chặn việc lộ email trên bảng xếp hạng bằng cách nào?**
   **Trả lời:** Quy tắc `match /leaderboard/{userId}` yêu cầu `request.auth.uid == userId` và `!('email' in request.resource.data)`, từ chối mọi thao tác ghi có chứa trường `email`.
3. **Khi học sinh bấm "Xóa dữ liệu tài khoản", những dữ liệu nào bị xóa?**
   **Trả lời:** Toàn bộ lịch sử Q&A (`qaDao`), kết quả quiz (`quizResultDao`), lịch sử XP (`userXpDao`), thời gian xem lại đáp án (`ReviewTimeTracker`), tài khoản cục bộ/Firebase và phiên đăng nhập hiện tại.


---

## Giai đoạn 12: Kiểm thử (Unit Test & Compose UI Test)

### Luồng hoạt động
1. **Unit Test (`app/src/test/...`)** chạy trực tiếp trên JVM (không cần máy ảo Android) để kiểm tra các hàm logic thuần:
   - `PasswordValidatorTest`: kiểm tra độ dài tối thiểu 8 ký tự, bắt buộc có chữ hoa, chữ thường và chữ số.
   - `QuestionNormalizerTest`: kiểm tra chuẩn hóa chữ thường, bỏ khoảng trắng thừa, bỏ dấu câu tiếng Việt/Unicode (`[^\p{L}\p{N}\s]`) và đo độ tương đồng Jaccard.
   - `XpCalculatorTest`: kiểm tra công thức tính XP, ngưỡng lên cấp 1..10 và mở khóa huy hiệu/avatar/theme.
   - `QuizScoreTest`: kiểm tra chấm điểm trắc nghiệm, trả lời ngắn, điền chỗ trống (không phân biệt hoa/thường và khoảng trắng hai đầu) và tính tỷ lệ phần trăm đúng.
2. **UI Test (`app/src/androidTest/...`)** sử dụng `createComposeRule()` chạy trên máy ảo `emulator-5554`:
   - `LoginFlowTest`: kiểm tra hiển thị thông báo lỗi email và thao tác chuyển tab giữa Đăng nhập / Đăng ký.
   - `AskAiFlowTest`: kiểm tra hiển thị thẻ câu trả lời mẫu, nút mở rộng *"Giải thích đơn giản hơn"*, nhập câu hỏi mới và bấm nút *"Hỏi AI"*.

### Câu hỏi giảng viên có thể hỏi
1. **Tại sao tách logic tính toán (XP, chuẩn hóa cache, validate mật khẩu) ra khỏi ViewModel/Android?**
   **Trả lời:** Vì các lớp thuần Kotlin không phụ thuộc `Context` hay Room nên chạy Unit Test trên JVM chỉ mất vài giây, không cần khởi động máy ảo.

---

## Giai đoạn 13: Hoàn thiện, rà soát và đóng gói

### Các hạng mục đã hoàn thiện
1. **Sửa cảnh báo deprecated:**
   - Thay `Icons.Filled.LibraryBooks` bằng `Icons.AutoMirrored.Filled.LibraryBooks` trong `LibraryScreen.kt`.
   - Thay `fallbackToDestructiveMigration()` bằng `fallbackToDestructiveMigration(dropAllTables = true)` trong `AppDatabase.kt`.
2. **Rà soát quy tắc comment:** Kiểm tra toàn bộ file `.kt` trong `app/src/main` đều có KDoc đầu file/class nêu rõ tầng, vai trò và file liên quan.
3. **Tài liệu bàn giao:** Hoàn thiện sơ đồ kiến trúc ở đầu `EXPLAIN.md`, nhật ký `DEV_LOG.md` và bảng kiểm `CHECKLIST.md`.
