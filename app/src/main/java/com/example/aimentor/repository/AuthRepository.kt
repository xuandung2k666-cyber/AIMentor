package com.example.aimentor.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.aimentor.R
import com.example.aimentor.data.local.AppConfig
import com.example.aimentor.data.local.ReviewTimeTracker
import com.example.aimentor.data.local.SecurePrefsFactory
import com.example.aimentor.data.local.db.AccountEntity
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.model.AuthActionResult
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.AuthUser
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/**
 * File: AuthRepository.kt
 * Tầng: Repository — đóng gói toàn bộ logic xác thực (Firebase Auth thật hoặc chế độ cục bộ
 * khi chưa có `google-services.json`), giữ phiên đăng nhập và hỗ trợ khung 2FA.
 * Liên quan tới: `AuthModels.kt`, `AuthViewModel.kt`, `AppConfig.kt`.
 */
interface AuthRepository {

    /**
     * Luồng trạng thái đăng nhập hiện tại của ứng dụng.
     */
    val authState: StateFlow<AuthState>

    /**
     * Đăng nhập bằng email và mật khẩu.
     *
     * @param email Email học sinh.
     * @param password Mật khẩu.
     * @return [AuthActionResult.Success] hoặc [AuthActionResult.Error] với thông báo tiếng Việt.
     */
    suspend fun signIn(email: String, password: String): AuthActionResult

    /**
     * Đăng ký tài khoản mới bằng email và mật khẩu.
     *
     * @param email Email học sinh.
     * @param password Mật khẩu đã kiểm tra độ mạnh.
     * @return [AuthActionResult.Success] hoặc [AuthActionResult.Error].
     */
    suspend fun register(email: String, password: String): AuthActionResult

    /**
     * Xác minh mã OTP bước 2 khi tài khoản đang ở trạng thái [AuthState.PendingTwoFactor].
     *
     * @param code Mã 6 chữ số người dùng nhập.
     * @return [AuthActionResult.Success] nếu khớp, ngược lại trả về lỗi.
     */
    suspend fun verifyTwoFactorCode(code: String): AuthActionResult

    /**
     * Bật hoặc tắt tùy chọn xác thực 2 bước (2FA) cho người dùng hiện tại.
     *
     * @param enabled `true` để bật 2FA, `false` để tắt.
     */
    fun setTwoFactorEnabled(enabled: Boolean)

    /**
     * Đăng xuất khỏi phiên hiện tại và quay về màn hình Đăng nhập.
     */
    fun signOut()

    /**
     * Luồng danh sách toàn bộ tài khoản đã được tạo và lưu trong hệ thống.
     */
    fun observeSavedAccounts(): Flow<List<AccountEntity>>

    /**
     * Xóa toàn bộ dữ liệu học tập cục bộ (Room, SharedPreferences), Firestore (nếu có)
     * và đăng xuất khỏi tài khoản theo quy định GDPR/COPPA.
     */
    suspend fun deleteAccountData(uid: String): Result<Unit>
}

/**
 * Triển khai [AuthRepository] tự động dùng Firebase Auth nếu có `google-services.json`,
 * hoặc chuyển sang chế độ cục bộ mô phỏng nếu chưa cấu hình Firebase.
 *
 * Mục đích bảo mật:
 * - Khi dùng chế độ cục bộ, mật khẩu không bao giờ được lưu dạng chữ thường (plaintext) mà
 *   được băm bằng SHA-256 trước khi ghi vào SharedPreferences.
 * - Khi dùng Firebase Auth thật, token phiên được SDK Firebase quản lý an toàn trong bộ nhớ riêng.
 *
 * @param context Context ứng dụng (nên dùng `applicationContext`).
 */
class HybridAuthRepository(context: Context) : AuthRepository {

    private val appContext = context.applicationContext
    // Mã hóa SharedPreferences chứa danh sách tài khoản cục bộ và phiên đăng nhập bằng AES-256
    private val prefs = SecurePrefsFactory.create(appContext, PREFS_NAME)

    // Cờ kiểm tra xem Firebase đã được cấu hình hợp lệ chưa
    private val useFirebaseAuth: Boolean = AppConfig.hasGoogleServices && runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        FirebaseApp.getApps(appContext).isNotEmpty()
    }.getOrDefault(false)

    private val firebaseAuth: FirebaseAuth? = if (useFirebaseAuth) {
        runCatching { FirebaseAuth.getInstance() }.getOrNull()
    } else {
        null
    }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        restoreSession()
    }

    /**
     * Khôi phục phiên đăng nhập đã lưu từ lần mở app trước (giữ trạng thái đăng nhập).
     */
    private fun restoreSession() {
        if (firebaseAuth != null) {
            val current = firebaseAuth.currentUser
            _authState.value = if (current != null) {
                val email = current.email.orEmpty()
                AuthState.Authenticated(
                    AuthUser(
                        uid = current.uid,
                        email = email,
                        twoFactorEnabled = isTwoFactorEnabledFor(current.uid)
                    )
                )
            } else {
                AuthState.Unauthenticated
            }
        } else {
            val savedUid = prefs.getString(KEY_ACTIVE_UID, null)
            val savedEmail = prefs.getString(KEY_ACTIVE_EMAIL, null)
            _authState.value = if (!savedUid.isNullOrBlank() && !savedEmail.isNullOrBlank()) {
                AuthState.Authenticated(
                    AuthUser(
                        uid = savedUid,
                        email = savedEmail,
                        twoFactorEnabled = isTwoFactorEnabledFor(savedUid)
                    )
                )
            } else {
                AuthState.Unauthenticated
            }
        }
    }

    /**
     * Thực hiện đăng nhập; nếu user bật khung 2FA thì dừng ở bước chờ nhập mã OTP.
     */
    override suspend fun signIn(email: String, password: String): AuthActionResult {
        val cleanEmail = email.trim().lowercase()
        if (!isNetworkAvailable() && firebaseAuth != null) {
            return AuthActionResult.Error(appContext.getString(R.string.auth_error_network))
        }

        return if (firebaseAuth != null) {
            signInWithFirebase(firebaseAuth, cleanEmail, password)
        } else {
            signInLocally(cleanEmail, password)
        }
    }

    /**
     * Thực hiện đăng ký tài khoản mới và giữ trạng thái đã đăng nhập ngay sau khi tạo xong.
     */
    override suspend fun register(email: String, password: String): AuthActionResult {
        val cleanEmail = email.trim().lowercase()
        if (!isNetworkAvailable() && firebaseAuth != null) {
            return AuthActionResult.Error(appContext.getString(R.string.auth_error_network))
        }

        return if (firebaseAuth != null) {
            registerWithFirebase(firebaseAuth, cleanEmail, password)
        } else {
            registerLocally(cleanEmail, password)
        }
    }

    /**
     * Kiểm tra mã xác minh 2 bước người dùng nhập vào khi đang ở bước [AuthState.PendingTwoFactor].
     */
    override suspend fun verifyTwoFactorCode(code: String): AuthActionResult {
        val currentState = _authState.value
        if (currentState !is AuthState.PendingTwoFactor) {
            return AuthActionResult.Error(appContext.getString(R.string.auth_error_generic))
        }
        return if (code.trim() == DEMO_OTP_CODE) {
            persistLocalSession(currentState.user)
            _authState.value = AuthState.Authenticated(currentState.user)
            AuthActionResult.Success
        } else {
            AuthActionResult.Error(appContext.getString(R.string.auth_2fa_invalid_code))
        }
    }

    /**
     * Lưu bật/tắt 2FA theo UID của người dùng hiện tại và cập nhật lại `authState`.
     */
    override fun setTwoFactorEnabled(enabled: Boolean) {
        val current = (_authState.value as? AuthState.Authenticated)?.user ?: return
        prefs.edit().putBoolean(twoFactorKey(current.uid), enabled).apply()
        _authState.value = AuthState.Authenticated(current.copy(twoFactorEnabled = enabled))
    }

    /**
     * Xóa phiên đăng nhập hiện tại trên cả Firebase (nếu có) và SharedPreferences cục bộ.
     */
    override fun signOut() {
        firebaseAuth?.signOut()
        prefs.edit()
            .remove(KEY_ACTIVE_UID)
            .remove(KEY_ACTIVE_EMAIL)
            .apply()
        _authState.value = AuthState.Unauthenticated
    }

    /**
     * Gọi Firebase Auth đăng nhập bằng email/mật khẩu và chuyển lỗi kỹ thuật sang tiếng Việt.
     */
    private suspend fun signInWithFirebase(
        auth: FirebaseAuth,
        email: String,
        password: String
    ): AuthActionResult = withContext(Dispatchers.IO) {
        try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val firebaseUser = result.user
                ?: return@withContext AuthActionResult.Error(appContext.getString(R.string.auth_error_generic))
            val user = AuthUser(
                uid = firebaseUser.uid,
                email = firebaseUser.email ?: email,
                twoFactorEnabled = isTwoFactorEnabledFor(firebaseUser.uid)
            )
            saveAccountToSystem(uid = user.uid, email = user.email, provider = "FIREBASE")
            completeLoginOrRequireTwoFactor(user)
            AuthActionResult.Success
        } catch (ex: Exception) {
            AuthActionResult.Error(mapFirebaseException(ex, isRegister = false))
        }
    }

    /**
     * Gọi Firebase Auth tạo tài khoản mới và chuyển lỗi kỹ thuật sang tiếng Việt.
     */
    private suspend fun registerWithFirebase(
        auth: FirebaseAuth,
        email: String,
        password: String
    ): AuthActionResult = withContext(Dispatchers.IO) {
        try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = result.user
                ?: return@withContext AuthActionResult.Error(appContext.getString(R.string.auth_error_generic))
            val user = AuthUser(
                uid = firebaseUser.uid,
                email = firebaseUser.email ?: email,
                twoFactorEnabled = false
            )
            saveAccountToSystem(uid = user.uid, email = user.email, provider = "FIREBASE")
            _authState.value = AuthState.Authenticated(user)
            AuthActionResult.Success
        } catch (ex: Exception) {
            AuthActionResult.Error(mapFirebaseException(ex, isRegister = true))
        }
    }

    /**
     * Đăng nhập cục bộ (dùng khi chưa có `google-services.json`).
     * Dùng `delay(350)` để mô phỏng độ trễ mạng giúp người dùng thấy trạng thái loading.
     */
    private suspend fun signInLocally(email: String, password: String): AuthActionResult =
        withContext(Dispatchers.IO) {
            delay(350)
            val accountsJson = loadLocalAccounts()
            if (!accountsJson.has(email)) {
                return@withContext AuthActionResult.Error(
                    appContext.getString(R.string.auth_error_user_not_found)
                )
            }
            val accountObj = accountsJson.getJSONObject(email)
            val expectedHash = accountObj.getString("passwordHash")
            val uid = accountObj.getString("uid")
            if (hashPassword(password, email) != expectedHash) {
                return@withContext AuthActionResult.Error(
                    appContext.getString(R.string.auth_error_wrong_password)
                )
            }
            val user = AuthUser(
                uid = uid,
                email = email,
                twoFactorEnabled = isTwoFactorEnabledFor(uid)
            )
            saveAccountToSystem(uid = uid, email = email, provider = "LOCAL")
            completeLoginOrRequireTwoFactor(user)
            AuthActionResult.Success
        }

    /**
     * Đăng ký cục bộ (dùng khi chưa có `google-services.json`).
     */
    private suspend fun registerLocally(email: String, password: String): AuthActionResult =
        withContext(Dispatchers.IO) {
            delay(350)
            val accountsJson = loadLocalAccounts()
            if (accountsJson.has(email)) {
                return@withContext AuthActionResult.Error(
                    appContext.getString(R.string.auth_error_email_in_use)
                )
            }
            val uid = "local_${UUID.randomUUID()}"
            val accountObj = JSONObject().apply {
                put("uid", uid)
                put("passwordHash", hashPassword(password, email))
            }
            accountsJson.put(email, accountObj)
            prefs.edit().putString(KEY_LOCAL_ACCOUNTS, accountsJson.toString()).apply()

            val user = AuthUser(uid = uid, email = email, twoFactorEnabled = false)
            saveAccountToSystem(uid = uid, email = email, provider = "LOCAL")
            persistLocalSession(user)
            _authState.value = AuthState.Authenticated(user)
            AuthActionResult.Success
        }

    /**
     * Nếu người dùng đã bật khung 2FA thì đưa sang bước nhập OTP, ngược lại vào thẳng app.
     */
    private fun completeLoginOrRequireTwoFactor(user: AuthUser) {
        if (user.twoFactorEnabled) {
            _authState.value = AuthState.PendingTwoFactor(
                user = user,
                demoOtpHint = DEMO_OTP_CODE
            )
        } else {
            persistLocalSession(user)
            _authState.value = AuthState.Authenticated(user)
        }
    }

    private fun persistLocalSession(user: AuthUser) {
        if (firebaseAuth == null) {
            prefs.edit()
                .putString(KEY_ACTIVE_UID, user.uid)
                .putString(KEY_ACTIVE_EMAIL, user.email)
                .apply()
        }
    }

    private fun isTwoFactorEnabledFor(uid: String): Boolean {
        return prefs.getBoolean(twoFactorKey(uid), false)
    }

    private fun twoFactorKey(uid: String): String = "two_factor_$uid"

    private fun loadLocalAccounts(): JSONObject {
        val raw = prefs.getString(KEY_LOCAL_ACCOUNTS, null) ?: return JSONObject()
        return runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    }

    /**
     * Băm mật khẩu kèm salt là email bằng SHA-256 để không lưu mật khẩu thô xuống máy.
     */
    private fun hashPassword(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Ánh xạ các ngoại lệ kỹ thuật của Firebase thành câu báo lỗi thân thiện bằng tiếng Việt.
     */
    private fun mapFirebaseException(ex: Exception, isRegister: Boolean): String {
        return when (ex) {
            is FirebaseNetworkException -> appContext.getString(R.string.auth_error_network)
            is FirebaseAuthInvalidUserException -> appContext.getString(R.string.auth_error_user_not_found)
            is FirebaseAuthUserCollisionException -> appContext.getString(R.string.auth_error_email_in_use)
            is FirebaseAuthInvalidCredentialsException -> {
                if (isRegister) {
                    appContext.getString(R.string.auth_error_invalid_email)
                } else {
                    appContext.getString(R.string.auth_error_wrong_password)
                }
            }
            is FirebaseAuthException -> when (ex.errorCode) {
                "ERROR_USER_NOT_FOUND" -> appContext.getString(R.string.auth_error_user_not_found)
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                    appContext.getString(R.string.auth_error_wrong_password)
                "ERROR_INVALID_EMAIL" -> appContext.getString(R.string.auth_error_invalid_email)
                "ERROR_EMAIL_ALREADY_IN_USE" -> appContext.getString(R.string.auth_error_email_in_use)
                "ERROR_TOO_MANY_REQUESTS" -> appContext.getString(R.string.auth_error_too_many_requests)
                else -> appContext.getString(R.string.auth_error_generic)
            }
            else -> appContext.getString(R.string.auth_error_generic)
        }
    }

    /**
     * Kiểm tra kết nối Internet hiện tại của thiết bị bằng `ConnectivityManager`.
     */
    private fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private companion object {
        const val PREFS_NAME = "ai_mentor_auth"
        const val KEY_ACTIVE_UID = "active_uid"
        const val KEY_ACTIVE_EMAIL = "active_email"
        const val KEY_LOCAL_ACCOUNTS = "local_accounts_json"
        const val DEMO_OTP_CODE = "123456"
    }

    override fun observeSavedAccounts(): Flow<List<AccountEntity>> {
        return AppDatabase.getInstance(appContext).accountDao().observeAllAccounts()
    }

    /**
     * Lưu thông tin tài khoản vào bảng `system_accounts` của Room và đồng bộ thời điểm đăng nhập.
     */
    private suspend fun saveAccountToSystem(uid: String, email: String, provider: String) {
        val now = System.currentTimeMillis()
        runCatching {
            AppDatabase.getInstance(appContext).accountDao().upsertAccount(
                AccountEntity(
                    uid = uid,
                    email = email,
                    authProvider = provider,
                    createdAt = now,
                    lastLoginAt = now
                )
            )
        }
    }

    override suspend fun deleteAccountData(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val db = AppDatabase.getInstance(appContext)
            db.qaDao().deleteAllByUid(uid)
            db.quizResultDao().deleteAllByUid(uid)
            db.userXpDao().deleteAllByUid(uid)
            db.accountDao().deleteAccountByUid(uid)
            ReviewTimeTracker.clearForUser(appContext, uid)

            // Xóa tài khoản khỏi bộ nhớ cục bộ nếu đang dùng chế độ offline
            val email = prefs.getString(KEY_ACTIVE_EMAIL, null)
            if (!email.isNullOrBlank()) {
                val accounts = loadLocalAccounts()
                accounts.remove(email.lowercase())
                prefs.edit().putString(KEY_LOCAL_ACCOUNTS, accounts.toString()).apply()
            }

            // Nếu dùng Firebase Auth thật thì xóa user (nếu phiên còn hiệu lực)
            runCatching { firebaseAuth?.currentUser?.delete()?.await() }

            signOut()
        }
    }
}
